package com.priyanshu.tideline.debug

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.widget.TextView
import com.priyanshu.tideline.Prefs
import com.priyanshu.tideline.core.LyricLine
import com.priyanshu.tideline.core.LyricsFile
import com.priyanshu.tideline.data.LyricsRepository
import com.priyanshu.tideline.widget.TidelineWidgetReceiver

/**
 * Debug-only stand-in for Spotify: publishes a media session with invented metadata and lyrics, so the
 * tracker, widget and lyrics screen can be tested on an emulator that has no Spotify.
 *
 *   adb shell am start -n com.markfoundry.tideline/com.priyanshu.tideline.debug.FakePlayerActivity --es mode lyrics
 *   adb shell am start -n com.markfoundry.tideline/com.priyanshu.tideline.debug.FakePlayerActivity --es mode nolyrics
 * Optional: --es art pale (a light cover), --es title "..." and --es artist "..." (long names).
 *
 * Once it runs, drive it like a player would (the session gets no media-button routing on an emulator):
 *   adb shell am broadcast -a com.markfoundry.tideline.FAKE --es act toggle   (or play, pause, next)
 */
class FakePlayerActivity : Activity() {
    private lateinit var session: MediaSession
    private var positionMs = 17_000L
    private var playing = true
    private var mode = "lyrics"
    private var trackNumber = 0
    private val driver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.getStringExtra("act")) {
                "play" -> setPlaying(true)
                "pause" -> setPlaying(false)
                "next" -> nextTrack()
                else -> setPlaying(!playing)
            }
            Log.i("Tideline", "FakePlayerActivity.driver: act=${intent.getStringExtra("act")}")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mode = intent.getStringExtra("mode") ?: "lyrics"
        Prefs.setAnyPlayer(this, true)
        setContentView(TextView(this).apply { text = "Fake player ($mode)"; setPadding(48, 96, 48, 48) })

        val trackId = "fake:$mode"
        if (mode == "lyrics") LyricsRepository(this).seedCache(LyricsFile(trackId, synced = true, lines = LYRICS))

        session = MediaSession(this, "TidelineFake").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = setPlaying(true)
                override fun onPause() = setPlaying(false)
                override fun onSkipToNext() { positionMs = 0; publishState() }
                override fun onSkipToPrevious() { positionMs = 0; publishState() }
                override fun onSeekTo(pos: Long) { positionMs = pos; publishState() }
            })
            val title = intent.getStringExtra("title") ?: if (mode == "lyrics") "Slow Tide Signal" else "Quiet Instrumental"
            setMetadata(metadata(trackId, title))
            isActive = true
        }
        publishState()
        registerReceiver(driver, IntentFilter("com.markfoundry.tideline.FAKE"), RECEIVER_EXPORTED)
        if (intent.hasExtra("lyrics")) {
            Prefs.setLyricsEnabled(this, intent.getBooleanExtra("lyrics", true))
            com.priyanshu.tideline.media.TrackerHolder.tracker?.onLyricsSettingChanged()
        }
        if (intent.hasExtra("floating")) {
            Prefs.setFloatingLyrics(this, intent.getBooleanExtra("floating", false))
            com.priyanshu.tideline.media.TrackerHolder.tracker?.syncOverlay()
        }
        if (intent.getBooleanExtra("pin", false)) {
            val manager = AppWidgetManager.getInstance(this)
            val pinned = manager.requestPinAppWidget(ComponentName(this, TidelineWidgetReceiver::class.java), null, null)
            Log.i("Tideline", "FakePlayerActivity.onCreate: requestPinAppWidget=$pinned")
        }
        Log.i("Tideline", "FakePlayerActivity.onCreate: session active mode=$mode")
    }

    override fun onDestroy() {
        unregisterReceiver(driver)
        session.release()
        super.onDestroy()
    }

    private fun metadata(trackId: String, title: String) = MediaMetadata.Builder()
        .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, trackId)
        .putString(MediaMetadata.METADATA_KEY_TITLE, title)
        .putString(MediaMetadata.METADATA_KEY_ARTIST, intent.getStringExtra("artist") ?: "Halcyon Static")
        .putString(MediaMetadata.METADATA_KEY_ALBUM, "Low Orbit Summer")
        .putLong(MediaMetadata.METADATA_KEY_DURATION, 228_000)
        .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art())
        .build()

    /** A new track, in the order Spotify reports it: metadata first, then the playback state. */
    private fun nextTrack() {
        trackNumber++
        positionMs = 0
        playing = true
        session.setMetadata(metadata("fake:$mode:$trackNumber", "Another Tide $trackNumber"))
        publishState()
    }

    private fun setPlaying(value: Boolean) {
        positionMs = currentPosition()
        playing = value
        publishState()
    }

    private fun currentPosition(): Long = if (playing) positionMs + (SystemClock.elapsedRealtime() - stamp) else positionMs
    private var stamp = SystemClock.elapsedRealtime()

    private fun publishState() {
        stamp = SystemClock.elapsedRealtime()
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SEEK_TO,
                )
                .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, positionMs, if (playing) 1f else 0f, stamp)
                .build(),
        )
    }

    private fun art(): Bitmap {
        val bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (intent.getStringExtra("art") == "pale") {
            // A light grey studio cover, the kind white text disappears on.
            paint.shader = LinearGradient(0f, 0f, 0f, 512f, intArrayOf(0xFFF4F2EE.toInt(), 0xFFD9D6D0.toInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, 512f, 512f, paint)
            paint.shader = null
            paint.color = 0xFFBDB8AE.toInt()
            canvas.drawCircle(256f, 230f, 90f, paint)
            canvas.drawOval(96f, 330f, 416f, 700f, paint)
            return bitmap
        }
        paint.shader = LinearGradient(0f, 0f, 512f, 512f, intArrayOf(0xFFFF7E5F.toInt(), 0xFFD6408F.toInt(), 0xFF3D2A86.toInt()), null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, 512f, 512f, paint)
        paint.shader = null
        paint.color = 0xFFFFD98A.toInt()
        canvas.drawCircle(350f, 160f, 60f, paint)
        paint.color = 0xFF140F36.toInt()
        canvas.drawOval(-120f, 360f, 640f, 760f, paint)
        return bitmap
    }

    private companion object {
        val LYRICS = listOf(
            "Streetlights hum a borrowed tune", "Your window glows a quiet blue", "I keep the radio turned down low",
            "So only the two of us know", "Every wave that left the shore", "Comes back softer than before",
            "We count the boats along the bay", "Pretend the night won't fade away", "Hold the signal, hold it slow",
            "The morning leans against the glass", "And all our small hours start to pass", "Keep the lights on, let them show",
        ).mapIndexed { index, text -> LyricLine(index * 5000L, text) }
    }
}
