package com.priyanshu.tideline.media

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import com.priyanshu.tideline.Prefs
import com.priyanshu.tideline.core.Consent
import com.priyanshu.tideline.core.LyricTimeline
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.PlayerStates
import com.priyanshu.tideline.data.ArtProcessor
import com.priyanshu.tideline.data.CoverDownload
import com.priyanshu.tideline.data.LyricsLoader
import com.priyanshu.tideline.data.LyricsRepository
import com.priyanshu.tideline.data.TidelineStore
import com.priyanshu.tideline.overlay.FloatingLyrics
import com.priyanshu.tideline.widget.TidelineWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import android.media.session.PlaybackState as AndroidPlaybackState

/**
 * Follows the player's media session and keeps [TidelineStore] and the widget up to date. Mirrors the
 * macOS PlaybackModel: one widget update per new track (after its art is in), an instant optimistic path
 * for play/pause, and re-reads shortly after a change while the player settles.
 */
class MediaTracker(context: Context) {
    private val app = context.applicationContext
    private val manager = app.getSystemService(MediaSessionManager::class.java)
    private val component = ComponentName(app, NowPlayingListener::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lyricsRepository = LyricsRepository(app)
    private val lyricsLoader = LyricsLoader(
        scope, lyricsRepository::lyrics, isCurrent = { TidelineStore.nowPlaying?.trackId == it },
    ) { file ->
        TidelineStore.setLyrics(file)
        publishWhenReady()
    }
    private val overlay = FloatingLyrics(app)
    private val artFollower = ArtFollower()
    private val coverDownload = CoverDownload()

    private var controllers: List<MediaController> = emptyList()
    private var refreshWork: Runnable? = null
    private var settleWork: List<Runnable> = emptyList()
    private var tickerJob: Job? = null
    private var artJob: Job? = null
    private var lastPublish = 0L
    private var lastRefreshAt = 0L
    private var clearWork: Runnable? = null

    // A new track is published once its art is in. The art comes from the player itself, so that wait is
    // short; lyrics come from the network, so they join in a second draw instead of holding the first.
    private var holding = false
    private var holdToken = 0
    private var awaitingArt = false

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: AndroidPlaybackState?) = onPlayerEvent()
        override fun onMetadataChanged(metadata: MediaMetadata?) = onPlayerEvent()
        override fun onSessionDestroyed() = onPlayerEvent()
    }
    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        setControllers(list.orEmpty())
    }
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_ON) {
                updateWidget()
                restartTicker()
            } else {
                tickerJob?.cancel()
                overlay.sync()
            }
        }
    }

    fun start() {
        TidelineStore.init(app)
        runCatching {
            manager.addOnActiveSessionsChangedListener(sessionsListener, component)
            setControllers(manager.getActiveSessions(component))
        }.onFailure { Log.e(TAG, "MediaTracker.start: ${it.message}") }
        app.registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }, Context.RECEIVER_NOT_EXPORTED)
        Log.i(TAG, "MediaTracker.start: started")
    }

    fun stop() {
        runCatching { manager.removeOnActiveSessionsChangedListener(sessionsListener) }
        runCatching { app.unregisterReceiver(screenReceiver) }
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = emptyList()
        overlay.hide()
        tickerJob?.cancel()
        handler.removeCallbacksAndMessages(null)
        scope.coroutineContext[Job]?.cancel()
    }

    /** Called when settings change (for example "any player"). */
    fun reselect() = requestRefresh()

    // region sessions

    private fun setControllers(list: List<MediaController>) {
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = list
        list.forEach { it.registerCallback(callback, handler) }
        val summary = list.joinToString { it.packageName }
        Log.i(TAG, "MediaTracker.setControllers: sessions=[$summary]")
        requestRefresh()
    }

    private fun onPlayerEvent() {
        TidelineWidget.eventAt = SystemClock.elapsedRealtime()
        requestRefresh()
    }

    /**
     * The player fires 10 to 15 callbacks within about 300 ms when a track changes. The first one is acted on
     * at once, if we have not just read, and a trailing read a moment later picks up the settled state.
     */
    private fun requestRefresh(trailingMs: Long = TRAILING_REFRESH_MS) {
        refreshWork?.let(handler::removeCallbacks)
        if (SystemClock.elapsedRealtime() - lastRefreshAt >= LEADING_GAP_MS) refresh()
        val work = Runnable { refresh() }
        refreshWork = work
        handler.postDelayed(work, trailingMs)
    }

    /** The player keeps settling its position for a moment after a change, so read it again a few times. */
    private fun scheduleSettleReads() {
        settleWork.forEach(handler::removeCallbacks)
        settleWork = listOf(500L, 1500L, 3000L).map { delay ->
            Runnable { refresh() }.also { handler.postDelayed(it, delay) }
        }
    }

    // endregion

    // region reading

    private fun refresh(allowClear: Boolean = false) {
        lastRefreshAt = SystemClock.elapsedRealtime()
        val controller = ControllerPicker.pick(controllers, Prefs.anyPlayer(app))
        val metadata = controller?.metadata
        val playback = controller?.playbackState
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
        val stateCode = playback?.state ?: AndroidPlaybackState.STATE_NONE
        val previous = TidelineStore.nowPlaying
        val state = PlayerStates.map(stateCode, previous?.state)
        if (controller == null || metadata == null || playback == null || title.isNullOrBlank() || state == null) {
            Log.i(TAG, "MediaTracker.refresh: no track controller=${controller?.packageName} " +
                "sessions=${controllers.size} anyPlayer=${Prefs.anyPlayer(app)} state=$stateCode title=$title")
            // A brief "nothing" in the middle of a track change must not wipe the art, so wait before clearing.
            if (allowClear) clearTrack() else scheduleClear()
            return
        }
        cancelClear()

        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()
        val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
        val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)
        val trackId = metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID) ?: "$title|$artist|$duration"
        val position = playback.position.coerceAtLeast(0)
        // Wall-clock time the player's position was valid: now, minus how stale its update is.
        val anchor = System.currentTimeMillis() - (SystemClock.elapsedRealtime() - playback.lastPositionUpdateTime)

        val sameTrack = previous?.trackId == trackId
        val next = NowPlaying(
            trackId = trackId, title = title, artist = artist, album = album, durationMs = duration,
            positionMs = position, positionAtMs = anchor, state = state,
            speed = playback.playbackSpeed.takeIf { it > 0f } ?: 1f,
            source = appLabel(controller.packageName),
            sourcePackage = controller.packageName,
            artVersion = if (sameTrack) previous.artVersion else 0,
        )
        val drift = if (sameTrack) kotlin.math.abs(next.positionMs - previous.positionAt(anchor)) else 0
        val stateChanged = previous?.state != next.state
        Log.i(TAG, "MediaTracker.refresh: pkg=${controller.packageName} sameTrack=$sameTrack state=$state drift=${drift}ms")
        TidelineStore.setNowPlaying(next)
        // The widget's own play/pause flips the stored state first, so the player's confirmation is no "change" below.
        overlay.sync()

        val artDue = artFollower.shouldLoad(trackId, artSource(metadata))
        // Same track but no answer for it yet (the lookup failed and gave up, or this process just started): ask again.
        if (sameTrack && Prefs.lyricsActive(app)) lyricsLoader.ensure(next, TidelineStore.lyrics)

        when {
            !sameTrack -> beginTrack(next, metadata)
            holding -> Unit
            stateChanged -> {
                publish()
                scheduleSettleReads()
            }
            drift > DRIFT_PUBLISH_MS && SystemClock.elapsedRealtime() - lastPublish > 1000 -> publish()
        }
        // The picture often comes in a later snapshot than the title. Load it then, instead of only once per track.
        if (sameTrack && artDue) loadArt(next, metadata, late = true)
        restartTicker()
    }

    private fun scheduleClear() {
        if (clearWork != null || TidelineStore.nowPlaying == null) return
        val work = Runnable {
            clearWork = null
            refresh(allowClear = true)
        }
        clearWork = work
        handler.postDelayed(work, CLEAR_DELAY_MS)
    }

    private fun cancelClear() {
        clearWork?.let(handler::removeCallbacks)
        clearWork = null
    }

    private fun clearTrack() {
        cancelClear()
        if (TidelineStore.nowPlaying == null) return
        holding = false
        tickerJob?.cancel()
        artJob?.cancel()
        artFollower.reset()
        TidelineStore.setNowPlaying(null)
        TidelineStore.setLyrics(null)
        ArtProcessor.clear(app)
        updateWidget()
    }

    // endregion

    // region new track

    private fun beginTrack(track: NowPlaying, metadata: MediaMetadata) {
        TidelineStore.setLyrics(null)
        awaitingArt = true
        holding = true
        holdToken += 1
        val token = holdToken
        loadLyrics(track)
        loadArt(track, metadata)
        handler.postDelayed({ endHold(token) }, HOLD_TIMEOUT_MS)
        scheduleSettleReads()
    }

    private fun endHold(token: Int) {
        if (!holding || token != holdToken) return
        holding = false
        publish()
    }

    private fun publishWhenReady() {
        if (!holding) return publish()
        if (!awaitingArt) {
            holding = false
            publish()
        }
    }

    /** Called when the lyrics switch changes or the disclosure is accepted: fetch for the current track, or drop what we have. */
    fun onLyricsSettingChanged() {
        val track = TidelineStore.nowPlaying
        if (Prefs.lyricsActive(app) && track != null) {
            loadLyrics(track)
        } else {
            lyricsLoader.cancel()
            TidelineStore.setLyrics(null)
            updateWidget()
        }
    }

    private fun loadLyrics(track: NowPlaying) {
        if (!Prefs.lyricsActive(app)) {
            lyricsLoader.cancel()
            TidelineStore.setLyrics(null)
            publishWhenReady()
            return
        }
        lyricsLoader.load(track)
    }

    /** [late]: art for a track that is already showing. A failed load then keeps the cover that is up. */
    private fun loadArt(track: NowPlaying, metadata: MediaMetadata, late: Boolean = false) {
        artJob?.cancel()
        artJob = scope.launch {
            Log.i(TAG, "MediaTracker.loadArt: metadata keys=${metadataKeys(metadata)}")
            val bitmap = withContext(Dispatchers.IO) { artBitmap(metadata) }
            if (TidelineStore.nowPlaying?.trackId != track.trackId) return@launch
            awaitingArt = false
            // Only the art field is written back, to the state as it is then: a copy taken here would undo a pause
            // or bring back a cleared track once the cover is processed.
            if (bitmap != null) {
                val version = withContext(Dispatchers.IO) {
                    // Writing the files cannot be interrupted. If the song was forgotten meanwhile (access taken
                    // away), the files just written belong to nothing and are removed again.
                    ArtProcessor.process(app, bitmap).also { if (TidelineStore.nowPlaying == null) ArtProcessor.clear(app) }
                }
                TidelineStore.setArtVersion(track.trackId, version)
            } else if (!late) {
                ArtProcessor.clear(app)
                TidelineStore.setArtVersion(track.trackId, 0)
            }
            publishWhenReady()
        }
    }

    private fun appLabel(packageName: String): String = runCatching {
        val info = app.packageManager.getApplicationInfo(packageName, 0)
        app.packageManager.getApplicationLabel(info).toString()
    }.getOrDefault(packageName)

    private fun metadataKeys(metadata: MediaMetadata): String = metadata.keySet().sorted().joinToString(",")

    /** A cheap fingerprint of the snapshot's art: the bitmap's size and a few of its pixels, and the art URI. */
    private fun artSource(metadata: MediaMetadata): ArtSource {
        val bitmap = ART_BITMAP_KEYS.firstNotNullOfOrNull { metadata.getBitmap(it) }
        val uri = ART_URI_KEYS.firstNotNullOfOrNull { metadata.getString(it) }
        val print = bitmap?.let { b ->
            // A hardware bitmap cannot be read: its size alone still tells a thumbnail from the full cover.
            val sample = runCatching {
                (1..3).flatMap { x -> (1..3).map { y -> b.getPixel(b.width * x / 4, b.height * y / 4) } }.hashCode()
            }.getOrDefault(0)
            "${b.width}x${b.height}:$sample"
        }
        return ArtSource(print, uri)
    }

    /** The bitmap if the player supplies one, otherwise whatever its art URI points at. */
    private fun artBitmap(metadata: MediaMetadata): Bitmap? {
        ART_BITMAP_KEYS.firstNotNullOfOrNull { metadata.getBitmap(it) }?.let { return it }
        val uri = ART_URI_KEYS.firstNotNullOfOrNull { metadata.getString(it) } ?: return null
        return runCatching {
            val parsed = Uri.parse(uri)
            if (parsed.scheme == "content" || parsed.scheme == "file" || parsed.scheme == "android.resource") {
                // On this phone: nothing is sent anywhere.
                return@runCatching app.contentResolver.openInputStream(parsed)?.use(BitmapFactory::decodeStream)
            }
            // A download tells a server what is playing here, so it waits for the disclosure like the lyrics do.
            if (!Consent.coverDownload(Prefs.disclosureAccepted(app))) return null
            // A player-supplied address on a server we do not control: HTTPS only, size and time capped (CoverDownload).
            coverDownload.fetch(uri)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        }.getOrNull()
    }

    // endregion

    // region widget

    private fun publish() {
        lastPublish = SystemClock.elapsedRealtime()
        updateWidget()
        restartTicker()
    }

    /** With the screen off nobody can see the widget, so nothing is drawn: turning the screen on draws it once. */
    private fun updateWidget() {
        overlay.sync()
        if (!RedrawPolicy.drawNow(screenOn())) return
        scope.launch { runCatching { TidelineWidget.refresh(app) } }
    }

    private fun screenOn(): Boolean = app.getSystemService(PowerManager::class.java)?.isInteractive != false

    /** Called when the floating-lyrics switch changes, its permission arrives, or play/pause is flipped by hand. */
    fun syncOverlay() {
        if (Looper.myLooper() == Looper.getMainLooper()) overlay.sync() else handler.post { overlay.sync() }
    }

    /**
     * Re-draws the widget once per lyric-line change (and every few seconds for the progress bar), only while
     * playing and the screen is on. The screen is checked again on every tick, not only when the screen-off
     * broadcast arrives.
     *
     * What this still costs, honestly: with the screen on and music playing, every tick is a full Glance update for
     * each widget (a DataStore write, a new RemoteViews, a binder call to the launcher), every 1.2 to 5 seconds,
     * and that includes time spent inside other apps, because Android does not tell a widget whether the home
     * screen is showing. The battery cost of that has not been measured.
     */
    private fun restartTicker() {
        tickerJob?.cancel()
        if (!RedrawPolicy.tickerRuns(TidelineStore.nowPlaying?.state, screenOn())) return
        tickerJob = scope.launch {
            while (isActive) {
                val track = TidelineStore.nowPlaying ?: break
                val untilLine = LyricTimeline.msUntilNextLine(track, TidelineStore.syncedLines(), System.currentTimeMillis())
                delay(RedrawPolicy.tickDelayMs(untilLine))
                if (!RedrawPolicy.tickerRuns(TidelineStore.nowPlaying?.state, screenOn())) break
                updateWidget()
            }
        }
    }

    // endregion

    private companion object {
        const val TAG = "Tideline"
        const val HOLD_TIMEOUT_MS = 500L
        const val TRAILING_REFRESH_MS = 80L
        const val LEADING_GAP_MS = 100L
        const val CLEAR_DELAY_MS = 1500L
        const val DRIFT_PUBLISH_MS = 600L
        val ART_BITMAP_KEYS = listOf(MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val ART_URI_KEYS = listOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
        )
    }
}

/** One tracker per process, started and stopped by the notification listener ([FollowLifecycle] holds the rules). */
object TrackerHolder {
    @Volatile
    private var app: Context? = null
    private val lifecycle = FollowLifecycle(
        create = { MediaTracker(checkNotNull(app)) },
        start = { it.start() },
        stop = { it.stop() },
    )

    val tracker: MediaTracker? get() = lifecycle.current

    /** The process started with access on (SelfHeal). */
    fun start(context: Context) {
        app = context.applicationContext
        lifecycle.ensure()
    }

    /** The notification listener is bound: a new tracker when it is the first, or when a disconnect came before. */
    fun connected(context: Context) {
        app = context.applicationContext
        lifecycle.connected()
    }

    fun disconnected(accessGranted: Boolean) = lifecycle.disconnected(accessGranted)

    /**
     * Notification access is off: drop the last song, so the widget and home screen stop showing one we cannot follow.
     * This runs when the process starts (Application.onCreate, through SelfHeal), so the file reads and deletes go
     * to a background thread and the widget is redrawn when they are done.
     */
    fun forget(context: Context) {
        val app = context.applicationContext
        forgetOn(
            background,
            open = { TidelineStore.init(app) },
            clearArt = { ArtProcessor.clear(app) },
            redraw = { CoroutineScope(Dispatchers.Main).launch { runCatching { TidelineWidget.refresh(app) } } },
        )
    }

    /** [forget] with its parts passed in, so a test can hold the executor and count what ran. */
    internal fun forgetOn(executor: Executor, open: () -> Unit, clearArt: () -> Unit, redraw: () -> Unit) {
        executor.execute {
            open()
            if (TidelineStore.nowPlaying == null && TidelineStore.lyrics == null) return@execute
            TidelineStore.setNowPlaying(null)
            TidelineStore.setLyrics(null)
            clearArt()
            redraw()
        }
    }

    private val background: Executor = Executors.newSingleThreadExecutor { task -> Thread(task, "tideline-forget").apply { isDaemon = true } }
}
