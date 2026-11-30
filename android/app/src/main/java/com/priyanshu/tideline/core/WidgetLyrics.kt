package com.priyanshu.tideline.core

/** What the widget does about lyrics for the current track. */
enum class LyricsMode {
    /** Switched off, or nothing is playing. */
    OFF,

    /** Switched on, and the lookup for this track has not come back yet. */
    PENDING,

    /** Switched on, but this track has no synced lyrics. */
    NONE,

    SYNCED,
}

object WidgetLyrics {
    /** Lines with words in them. Blank lines and bare notes mark instrumental gaps, which the widget never draws. */
    fun sung(lines: List<LyricLine>): List<LyricLine> = lines.filter { line -> line.text.any(Char::isLetterOrDigit) }

    fun mode(enabled: Boolean, track: NowPlaying?, file: LyricsFile?): LyricsMode = when {
        !enabled || track == null -> LyricsMode.OFF
        file == null || file.trackId != track.trackId -> LyricsMode.PENDING
        file.synced && sung(file.lines).isNotEmpty() -> LyricsMode.SYNCED
        else -> LyricsMode.NONE
    }

    /** The line for a one-line slot: the current one, or the one coming up before the first line is sung. */
    fun headline(window: LyricWindow): String? = window.current ?: window.next.firstOrNull()
}
