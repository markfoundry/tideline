package com.priyanshu.tideline.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerStatesTest {
    @Test fun noneAndStoppedMeanNothingToShow() {
        assertNull(PlayerStates.map(0, PlaybackState.PLAYING))
        assertNull(PlayerStates.map(1, PlaybackState.PAUSED))
    }

    @Test fun playingLikeStatesPlay() {
        listOf(3, 4, 5, 6).forEach { assertEquals(PlaybackState.PLAYING, PlayerStates.map(it, PlaybackState.PAUSED)) }
    }

    @Test fun pausedPauses() {
        assertEquals(PlaybackState.PAUSED, PlayerStates.map(2, PlaybackState.PLAYING))
    }

    @Test fun transitionalStatesKeepWhatWasShown() {
        // connecting (8), skipping to previous / next / queue item (9, 10, 11), error (7)
        listOf(7, 8, 9, 10, 11).forEach {
            assertEquals(PlaybackState.PLAYING, PlayerStates.map(it, PlaybackState.PLAYING))
            assertEquals(PlaybackState.PAUSED, PlayerStates.map(it, PlaybackState.PAUSED))
        }
    }

    @Test fun transitionalStateWithNothingShownBeforeDefaultsToPaused() {
        assertEquals(PlaybackState.PAUSED, PlayerStates.map(10, null))
    }

    @Test fun playingBeatsPausedBeatsEmpty() {
        assertEquals(2, PlayerStates.rank(3, hasTitle = true))
        assertEquals(1, PlayerStates.rank(2, hasTitle = true))
        assertEquals(0, PlayerStates.rank(0, hasTitle = false))
    }

    @Test fun pausedSessionWithoutATitleOrAStoppedOneHasNothingToShow() {
        assertEquals(0, PlayerStates.rank(2, hasTitle = false))
        assertEquals(0, PlayerStates.rank(1, hasTitle = true))
    }
}
