package com.priyanshu.tideline.ui

import com.priyanshu.tideline.core.LyricLine
import com.priyanshu.tideline.core.LyricTimeline
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeModelsTest {
    private val at = 1_000_000L

    /** Paused, so the position does not move with the clock. */
    private fun track(positionMs: Long, source: String = "Spotify") = NowPlaying(
        "t", "Title", "Artist", "Album", durationMs = 60_000, positionMs = positionMs, positionAtMs = at,
        state = PlaybackState.PAUSED, source = source,
    )

    private val lines = listOf(LyricLine(5_000, "First"), LyricLine(10_000, ""), LyricLine(15_000, "Third"))

    // region setup steps

    @Test
    fun everyStepIsPendingOnAFreshInstall() {
        assertEquals(listOf(SetupStep.NOTIFICATION_ACCESS, SetupStep.ADD_WIDGET), pendingSetupSteps(accessGranted = false, widgetAdded = false))
    }

    @Test
    fun onlyTheMissingStepIsPending() {
        assertEquals(listOf(SetupStep.ADD_WIDGET), pendingSetupSteps(accessGranted = true, widgetAdded = false))
        assertEquals(listOf(SetupStep.NOTIFICATION_ACCESS), pendingSetupSteps(accessGranted = false, widgetAdded = true))
    }

    @Test
    fun nothingIsPendingOnceBothAreDone() {
        assertTrue(pendingSetupSteps(accessGranted = true, widgetAdded = true).isEmpty())
    }

    // endregion

    // region hero mode

    @Test
    fun noAccessHidesAStoredTrack() {
        assertEquals(HeroMode.NeedsAccess, heroMode(accessGranted = false, track = track(0), anyPlayer = true))
        assertEquals(HeroMode.NeedsAccess, heroMode(accessGranted = false, track = null, anyPlayer = false))
    }

    @Test
    fun idleKnowsWhichPlayersCount() {
        assertEquals(HeroMode.Idle(anyPlayer = false), heroMode(accessGranted = true, track = null, anyPlayer = false))
        assertEquals(HeroMode.Idle(anyPlayer = true), heroMode(accessGranted = true, track = null, anyPlayer = true))
    }

    @Test
    fun sourceIsNamedOnlyInAnyPlayerMode() {
        val playing = track(0, source = "YouTube Music")
        assertEquals(HeroMode.Playing(playing, "YouTube Music"), heroMode(accessGranted = true, track = playing, anyPlayer = true))
        assertEquals(HeroMode.Playing(playing, null), heroMode(accessGranted = true, track = playing, anyPlayer = false))
        val unnamed = track(0, source = "")
        assertEquals(HeroMode.Playing(unnamed, null), heroMode(accessGranted = true, track = unnamed, anyPlayer = true))
    }

    // endregion

    // region lyric line

    @Test
    fun lyricIsTheLineBeingSung() {
        assertEquals("First", heroLyric(track(6_000), lines, at, lyricsOn = true))
        assertEquals("Third", heroLyric(track(40_000), lines, at, lyricsOn = true))
    }

    @Test
    fun lyricUsesTheDisplayLead() {
        val justBefore = 10_000 - LyricTimeline.DISPLAY_LEAD_MS
        assertEquals("♪", heroLyric(track(justBefore), lines, at, lyricsOn = true))
    }

    @Test
    fun blankLineShowsANote() {
        assertEquals("♪", heroLyric(track(11_000), lines, at, lyricsOn = true))
    }

    @Test
    fun noLyricBeforeTheFirstLine() {
        assertNull(heroLyric(track(1_000), lines, at, lyricsOn = true))
    }

    @Test
    fun noLyricWhenOffMissingOrIdle() {
        assertNull(heroLyric(track(6_000), lines, at, lyricsOn = false))
        assertNull(heroLyric(track(6_000), emptyList(), at, lyricsOn = true))
        assertNull(heroLyric(null, lines, at, lyricsOn = true))
    }

    // endregion
}
