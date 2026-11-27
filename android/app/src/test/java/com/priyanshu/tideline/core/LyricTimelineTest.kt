package com.priyanshu.tideline.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricTimelineTest {
    private val lines = listOf(
        LyricLine(1000, "one"), LyricLine(5000, "two"), LyricLine(9000, ""), LyricLine(12000, "four"),
    )

    private fun track(position: Long, state: PlaybackState = PlaybackState.PLAYING, at: Long = 1_000_000) =
        NowPlaying("t", "T", "A", "B", durationMs = 20_000, positionMs = position, positionAtMs = at, state = state)

    @Test
    fun currentIndexBoundaries() {
        assertNull(LyricTimeline.currentIndex(lines, 0))
        assertEquals(0, LyricTimeline.currentIndex(lines, 1000))
        assertEquals(0, LyricTimeline.currentIndex(lines, 4999))
        assertEquals(1, LyricTimeline.currentIndex(lines, 5000))
        assertEquals(3, LyricTimeline.currentIndex(lines, 99_999))
        assertNull(LyricTimeline.currentIndex(emptyList(), 500))
    }

    @Test
    fun windowShowsNoteForBlankAndClampsEnds() {
        val w = LyricTimeline.window(lines, 1, 3)
        assertEquals(LyricWindow("one", "two", listOf("♪", "four"), 1), w)
        assertEquals(listOf("one", "two"), LyricTimeline.window(lines, null, 2).next)
        assertEquals(LyricWindow.EMPTY, LyricTimeline.window(emptyList(), null, 2))
    }

    @Test
    fun rowsKeepStableIdsAcrossUpdates() {
        val before = LyricTimeline.window(lines, 1, 2).rows
        val after = LyricTimeline.window(lines, 2, 2).rows
        assertEquals(listOf(0, 1, 2, 3), before.map { it.id })
        assertEquals(listOf(1, 2, 3), after.map { it.id })
        assertEquals(listOf(1), before.filter { it.isCurrent }.map { it.id })
        assertEquals(listOf(2), after.filter { it.isCurrent }.map { it.id })
        assertEquals(listOf(0, 1), LyricTimeline.window(lines, null, 2).rows.map { it.id })
    }

    @Test
    fun displayLeadShowsLineEarly() {
        // 4900 ms in; line two starts at 5000, inside the 250 ms lead, so it is already current.
        assertEquals(1, LyricTimeline.indexAt(track(4900), lines, nowMs = 1_000_000))
        assertEquals(0, LyricTimeline.indexAt(track(4600), lines, nowMs = 1_000_000))
    }

    @Test
    fun msUntilNextLineAccountsForLeadAndPause() {
        // At 6000 the next line starts at 9000; with the 250 ms lead it should switch in 2750 ms.
        assertEquals(2750L, LyricTimeline.msUntilNextLine(track(6000), lines, 1_000_000))
        assertNull(LyricTimeline.msUntilNextLine(track(6000, PlaybackState.PAUSED), lines, 1_000_000))
        assertNull(LyricTimeline.msUntilNextLine(track(15_000), lines, 1_000_000))
    }
}
