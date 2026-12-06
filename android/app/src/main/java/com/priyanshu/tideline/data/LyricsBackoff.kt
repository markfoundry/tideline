package com.priyanshu.tideline.data

/** How long to wait before asking for lyrics again after a failed lookup. Slower each time, then it gives up. */
object LyricsBackoff {
    private val delaysMs = longArrayOf(5_000, 15_000, 30_000, 60_000, 120_000, 300_000, 300_000)

    /** Wait before retry number [retry] (0 is the first retry), or null when it is time to stop trying. */
    fun delayMs(retry: Int): Long? = delaysMs.getOrNull(retry)
}
