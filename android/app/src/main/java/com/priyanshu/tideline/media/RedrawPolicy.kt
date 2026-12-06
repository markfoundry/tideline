package com.priyanshu.tideline.media

import com.priyanshu.tideline.core.PlaybackState

/** When the widget is worth redrawing. Kept free of Android types so it runs in JVM tests. */
object RedrawPolicy {
    const val PROGRESS_MS = 5000L
    const val MIN_TICK_MS = 1200L

    /** The line-by-line ticker only runs while a song plays and the screen is on. */
    fun tickerRuns(state: PlaybackState?, screenOn: Boolean): Boolean = state == PlaybackState.PLAYING && screenOn

    /** Any redraw waits for the screen: a widget nobody can see is not drawn. */
    fun drawNow(screenOn: Boolean): Boolean = screenOn

    /** Until the next lyric line, but never more often than [MIN_TICK_MS] or less often than [PROGRESS_MS]. */
    fun tickDelayMs(untilNextLineMs: Long?): Long = (untilNextLineMs ?: PROGRESS_MS).coerceIn(MIN_TICK_MS, PROGRESS_MS)
}
