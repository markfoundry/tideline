package com.priyanshu.tideline.data

import android.content.Context
import com.priyanshu.tideline.core.Json
import com.priyanshu.tideline.core.LyricsFile
import com.priyanshu.tideline.core.NowPlaying
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The state the widget draws. Held in memory and mirrored to files, so a widget callback that runs in a
 * freshly started process sees the same state as the media tracker. Both live in the same app.
 */
object TidelineStore {
    private var dir: File? = null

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
        val files = context.applicationContext.filesDir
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
        val file = dir?.let { File(it, NOW_FILE) } ?: return
        if (value == null) file.delete() else file.writeText(Json.encode(value))
    }

    @Synchronized
    fun setLyrics(value: LyricsFile?) {
        lyrics = value
        revision.value += 1
        val file = dir?.let { File(it, LYRICS_FILE) } ?: return
        if (value == null) file.delete() else file.writeText(Json.encode(value))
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
