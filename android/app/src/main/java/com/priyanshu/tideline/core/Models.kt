package com.priyanshu.tideline.core

enum class PlaybackState { PLAYING, PAUSED, STOPPED }

/** What we know about the current track. Positions are wall-clock based, like the macOS app. */
data class NowPlaying(
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    /** Playback position at [positionAtMs]. */
    val positionMs: Long,
    /** Wall-clock epoch millis at which [positionMs] was valid. */
    val positionAtMs: Long,
    val state: PlaybackState,
    val speed: Float = 1f,
    /** Display name of the player, for example Spotify. */
    val source: String = "",
    /** Package name of the player, so the widget can open it. */
    val sourcePackage: String = "",
    /** Bumped whenever the art files on disk are replaced, so the widget knows to reload them. */
    val artVersion: Long = 0,
) {
    private val upperBound: Long get() = if (durationMs > 0) durationMs else Long.MAX_VALUE

    /** Position at [nowMs]. Only advances while playing, clamped to the track. */
    fun positionAt(nowMs: Long): Long {
        if (state != PlaybackState.PLAYING) return positionMs.coerceIn(0, upperBound)
        val elapsed = ((nowMs - positionAtMs) * speed).toLong()
        return (positionMs + elapsed).coerceIn(0, upperBound)
    }

    fun fraction(nowMs: Long): Float =
        if (durationMs <= 0) 0f else (positionAt(nowMs).toFloat() / durationMs).coerceIn(0f, 1f)

    /**
     * A track read back from disk by a new process. Whatever was playing when it was saved is not known to be
     * playing now, so it is shown frozen until the media session says otherwise.
     */
    fun pausedIfPlaying(): NowPlaying = if (state == PlaybackState.PLAYING) copy(state = PlaybackState.PAUSED) else this

    /** State straight after a play/pause tap, before the player confirms. Stopped stays stopped. */
    fun togglingPlayback(nowMs: Long): NowPlaying {
        if (state == PlaybackState.STOPPED) return this
        return copy(
            positionMs = positionAt(nowMs),
            positionAtMs = nowMs,
            state = if (state == PlaybackState.PLAYING) PlaybackState.PAUSED else PlaybackState.PLAYING,
        )
    }
}

data class LyricLine(val startMs: Long, val text: String)

/** Lyrics for one track. [synced] false means plain text, so [LyricLine.startMs] is meaningless. */
data class LyricsFile(
    val trackId: String,
    val synced: Boolean,
    val instrumental: Boolean = false,
    val lines: List<LyricLine>,
    /** The lookup did not get an answer (no network, timeout, server error). Not "no lyrics": it is tried again and never cached. */
    val failed: Boolean = false,
) {
    companion object {
        fun none(trackId: String) = LyricsFile(trackId, synced = false, lines = emptyList())
        fun failed(trackId: String) = LyricsFile(trackId, synced = false, lines = emptyList(), failed = true)
    }
}

/** One visible lyric line. [id] is the line's index in the song, so it keeps its identity between updates. */
data class LyricRow(val id: Int, val text: String, val isCurrent: Boolean)

data class LyricWindow(
    val previous: String? = null,
    val current: String? = null,
    val next: List<String> = emptyList(),
    /** Index of [current] in the song. Null before the first line, when [next] starts at line 0. */
    val currentIndex: Int? = null,
) {
    val rows: List<LyricRow>
        get() {
            val base = currentIndex ?: 0
            val rows = mutableListOf<LyricRow>()
            previous?.let { rows += LyricRow(base - 1, it, false) }
            current?.let { rows += LyricRow(base, it, true) }
            val firstNext = if (current == null) base else base + 1
            next.forEachIndexed { offset, text -> rows += LyricRow(firstNext + offset, text, false) }
            return rows
        }

    companion object {
        val EMPTY = LyricWindow()
    }
}
