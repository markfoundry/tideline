package com.priyanshu.tideline.data

import android.content.Context
import com.priyanshu.tideline.core.Json
import com.priyanshu.tideline.core.LyricsFile
import com.priyanshu.tideline.core.NowPlaying
import android.util.Log
import java.io.File
import java.io.IOException
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The state the widget draws. Held in memory and mirrored to files, so a widget callback that runs in a
 * freshly started process sees the same state as the media tracker. Both live in the same app.
 *
 * The memory copy changes at once, on the caller's thread. The files are written afterwards on one background
 * thread, in the order the changes were made, each as an atomic replace ([AtomicFiles]): the player fires 10 to 15
 * events per track change on the main thread and none of them waits for the disk. A process killed in between
 * loses at most the last few changes, which the next read of the player puts right.
 */
object TidelineStore {
    private var dir: File? = null
    private var writer: Executor = Executors.newSingleThreadExecutor { task -> Thread(task, "tideline-store").apply { isDaemon = true } }

    @Volatile
    var nowPlaying: NowPlaying? = null
        private set

    @Volatile
    var lyrics: LyricsFile? = null
        private set

    private val revision = MutableStateFlow(0L)

    /** Ticks on every change to [nowPlaying] or [lyrics], so a screen can re-read them. */
    val changes: StateFlow<Long> get() = revision

    @Synchronized
    fun init(context: Context) {
        if (dir != null) return
        open(context.applicationContext.filesDir)
    }

    /** Tests: use [files] as the folder and [executor] for the writes, and read whatever is there. */
    @Synchronized
    internal fun open(files: File, executor: Executor? = null) {
        executor?.let { writer = it }
        dir = files
        nowPlaying = File(files, NOW_FILE).takeIf { it.exists() }?.readText()?.let(Json::decodeNowPlaying)?.pausedIfPlaying()
        lyrics = File(files, LYRICS_FILE).takeIf { it.exists() }?.readText()?.let(Json::decodeLyrics)
    }

    fun artFile(context: Context) = File(context.applicationContext.filesDir, ART_FILE)
    fun backdropFile(context: Context) = File(context.applicationContext.filesDir, BACKDROP_FILE)

    @Synchronized
    fun setNowPlaying(value: NowPlaying?) {
        nowPlaying = value
        revision.value += 1
        persist(NOW_FILE, value?.let(Json::encode))
    }

    /**
     * Records a new cover for [trackId] and nothing else. The cover is processed off the main thread, and the track
     * may have been paused, moved on or cleared meanwhile: this changes only the art field of whatever is current
     * now, and does nothing (false) when that is no longer the same track.
     */
    @Synchronized
    fun setArtVersion(trackId: String, version: Long): Boolean {
        val current = nowPlaying?.takeIf { it.trackId == trackId } ?: return false
        setNowPlaying(current.copy(artVersion = version))
        return true
    }

    @Synchronized
    fun setLyrics(value: LyricsFile?) {
        lyrics = value
        revision.value += 1
        persist(LYRICS_FILE, value?.let(Json::encode))
    }

    /** Queues the write (or the delete, for null). Called under the lock, so the queue order is the change order. */
    private fun persist(name: String, text: String?) {
        val file = dir?.let { File(it, name) } ?: return
        writer.execute {
            try {
                if (text == null) file.delete() else AtomicFiles.write(file, text)
            } catch (e: IOException) {
                Log.e("Tideline", "TidelineStore.persist: file=$name ${e.message}")
            }
        }
    }

    /** Flips play/pause right away, before the player confirms, so the widget can redraw instantly. */
    @Synchronized
    fun togglePlayPause(nowMs: Long = System.currentTimeMillis()): NowPlaying? {
        val flipped = nowPlaying?.takeIf { it.state != com.priyanshu.tideline.core.PlaybackState.STOPPED }
            ?.togglingPlayback(nowMs) ?: return null
        setNowPlaying(flipped)
        return flipped
    }

    /** Lines the widget may show: only synced lyrics for the current track. */
    fun syncedLines(): List<com.priyanshu.tideline.core.LyricLine> {
        val track = nowPlaying ?: return emptyList()
        val file = lyrics ?: return emptyList()
        return if (file.synced && file.trackId == track.trackId) file.lines else emptyList()
    }

    private const val NOW_FILE = "now.json"
    private const val LYRICS_FILE = "lyrics.json"
    private const val ART_FILE = "art.jpg"
    private const val BACKDROP_FILE = "backdrop.jpg"
}
