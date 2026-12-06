package com.priyanshu.tideline.media

import com.priyanshu.tideline.core.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RedrawPolicyTest {
    @Test fun theTickerRunsOnlyWhilePlayingWithTheScreenOn() {
        assertTrue(RedrawPolicy.tickerRuns(PlaybackState.PLAYING, screenOn = true))
        assertFalse("screen off: no line-by-line redraws", RedrawPolicy.tickerRuns(PlaybackState.PLAYING, screenOn = false))
        assertFalse(RedrawPolicy.tickerRuns(PlaybackState.PAUSED, screenOn = true))
        assertFalse(RedrawPolicy.tickerRuns(PlaybackState.STOPPED, screenOn = true))
        assertFalse(RedrawPolicy.tickerRuns(null, screenOn = true))
    }

    @Test fun nothingIsDrawnWhileTheScreenIsOff() {
        assertFalse(RedrawPolicy.drawNow(screenOn = false))
        assertTrue(RedrawPolicy.drawNow(screenOn = true))
    }

    @Test fun ticksFollowTheNextLineWithinLimits() {
        assertEquals(3000L, RedrawPolicy.tickDelayMs(3000))
        assertEquals("never a tight loop", 1200L, RedrawPolicy.tickDelayMs(40))
        assertEquals(5000L, RedrawPolicy.tickDelayMs(60_000))
        assertEquals("no lyrics: the progress bar only", 5000L, RedrawPolicy.tickDelayMs(null))
    }
}
