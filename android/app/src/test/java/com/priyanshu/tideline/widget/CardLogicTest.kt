package com.priyanshu.tideline.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardLogicTest {
    @Test fun clocks() {
        assertEquals("1:42", clock(102_000))
        assertEquals("0:00", clock(-5))
        assertEquals("-2:06", remainingClock(102_000, 228_000))
        assertEquals("-0:00", remainingClock(300_000, 228_000))
        assertEquals("", remainingClock(10_000, 0))
    }

    @Test fun variantFollowsTheVisibleSizeOnAGalaxyS24() {
        assertEquals(CardVariant.SMALL, cardVariant(167f, 189f, lyricLines = true))
        assertEquals(CardVariant.STRIP, cardVariant(357f, 87f, lyricLines = true))
        assertEquals(CardVariant.MEDIUM, cardVariant(357f, 189f, lyricLines = true))
        assertEquals(CardVariant.TALL, cardVariant(357f, 275f, lyricLines = true))
    }

    @Test fun noLyricLinesMeansTheCoverLayout() {
        assertEquals(CardVariant.COVER, cardVariant(357f, 189f, lyricLines = false))
        assertEquals(CardVariant.COVER, cardVariant(357f, 360f, lyricLines = false))
        assertEquals(CardVariant.STRIP, cardVariant(357f, 87f, lyricLines = false))
    }

    @Test fun lyricRoomGrowsWithHeight() {
        assertEquals(LyricRoom(previous = true, currentLines = 1, next = 2), lyricRoom(275f))
        assertEquals(LyricRoom(previous = true, currentLines = 2, next = 3), lyricRoom(363f))
        assertEquals(LyricRoom(previous = false, currentLines = 1, next = 1), lyricRoom(240f))
    }

    @Test fun largerTextLeavesRoomForFewerLyricRows() {
        // 4x3 on a Galaxy S24: four rows at the default size. At the largest size the widget follows, the fourth
        // was cut in half by the progress bar.
        assertEquals(LyricRoom(previous = false, currentLines = 1, next = 1), lyricRoom(275f, textScale = MAX_TEXT_SCALE))
        // 4x4 still has room for the line before and three after, with the current line on one row.
        assertEquals(LyricRoom(previous = true, currentLines = 1, next = 3), lyricRoom(363f, textScale = MAX_TEXT_SCALE))
        // Smaller text never adds rows the layout was not drawn for.
        assertEquals(lyricRoom(275f), lyricRoom(275f, textScale = MIN_TEXT_SCALE))
    }

    @Test fun lumaOfBlackWhiteAndBrightest() {
        assertEquals(0f, luma(0xFF000000.toInt()), 0.001f)
        assertEquals(1f, luma(0xFFFFFFFF.toInt()), 0.001f)
        assertEquals(1f, brightestLuma(intArrayOf(0xFF102030.toInt(), 0xFFFFFFFF.toInt())), 0.001f)
        assertEquals(0f, brightestLuma(IntArray(0)), 0.001f)
    }

    @Test fun onlyPaleCoversGetASecondScrim() {
        assertEquals(1, coverScrimLayers(0.3f))
        assertEquals(1, coverScrimLayers(0.6f))
        assertEquals(2, coverScrimLayers(0.85f))
    }

    @Test fun darkCoversKeepTheFloor() {
        assertEquals(0f, veilAlpha(0.2f), 0.001f)
        assertEquals(0.3f, veilAlpha(0.2f, floor = 0.3f), 0.001f)
    }

    @Test fun paleCoversAreVeiledDownToReadable() {
        for (brightness in listOf(0.5f, 0.7f, 0.85f, 1f)) {
            val alpha = veilAlpha(brightness, cap = 1f)
            val result = brightness * (1 - alpha) + 0.08f * alpha
            assertTrue("brightness $brightness gives $result", result <= TEXT_SAFE_LUMA + 0.001f)
        }
        assertEquals(0.6f, veilAlpha(1f, cap = 0.6f), 0.001f)
    }

    @Test fun textFollowsTheUsersSizeSettingUpToTheCap() {
        assertEquals(1f, textScale(1f), 0f)
        assertEquals(1.15f, textScale(1.15f), 0f)
        assertEquals(1.3f, textScale(1.3f), 0f)
        assertEquals("larger settings stop at the cap, so the widget does not overflow", 1.3f, textScale(2f), 0f)
        assertEquals("a smaller setting is followed too", 0.85f, textScale(0.85f), 0f)
    }

    @Test fun theSystemsOwnScalingIsCorrectedToTheCappedScale() {
        // The launcher multiplies sp by the whole setting; the correction leaves exactly textScale().
        for (setting in listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 2f)) {
            assertEquals("setting $setting", textScale(setting), setting * spCorrection(setting), 0.0001f)
        }
        assertEquals("nothing is cancelled inside the range", 1f, spCorrection(1.15f), 0f)
        assertEquals(1f, spCorrection(0f), 0f)
    }
}
