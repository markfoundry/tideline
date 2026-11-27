package com.priyanshu.tideline.core

object LyricTimeline {
    /** Lines are shown this much early. A line that arrives late reads as lag, an early one does not. */
    const val DISPLAY_LEAD_MS = 250L

    /** Index of the line being sung at [positionMs]: the last line that has started. Null before the first. */
    fun currentIndex(lines: List<LyricLine>, positionMs: Long): Int? {
        var low = 0
        var high = lines.size - 1
        var found: Int? = null
        while (low <= high) {
            val mid = (low + high) / 2
            if (lines[mid].startMs <= positionMs) {
                found = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return found
    }

    /** Current line plus neighbours. Blank lines (instrumental gaps) show as a note. */
    fun window(lines: List<LyricLine>, index: Int?, nextCount: Int): LyricWindow {
        fun text(i: Int) = lines[i].text.ifEmpty { "♪" }
        if (lines.isEmpty()) return LyricWindow.EMPTY
        if (index == null) {
            return LyricWindow(next = (0 until minOf(nextCount, lines.size)).map(::text))
        }
        val nextRange = (index + 1) until minOf(index + 1 + nextCount, lines.size)
        return LyricWindow(
            previous = if (index > 0) text(index - 1) else null,
            current = text(index),
            next = nextRange.map(::text),
            currentIndex = index,
        )
    }

    /** Index to show at [nowMs], including the display lead. */
    fun indexAt(track: NowPlaying, lines: List<LyricLine>, nowMs: Long): Int? =
        currentIndex(lines, track.positionAt(nowMs) + DISPLAY_LEAD_MS)

    /** Milliseconds until the visible line should change, or null if it never will. */
    fun msUntilNextLine(track: NowPlaying, lines: List<LyricLine>, nowMs: Long): Long? {
        if (track.state != PlaybackState.PLAYING || lines.isEmpty()) return null
        val position = track.positionAt(nowMs) + DISPLAY_LEAD_MS
        val next = lines.firstOrNull { it.startMs > position } ?: return null
        return ((next.startMs - position) / track.speed).toLong().coerceAtLeast(0)
    }
}
