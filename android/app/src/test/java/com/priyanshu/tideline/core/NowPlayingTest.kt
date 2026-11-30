package com.priyanshu.tideline.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NowPlayingTest {
    private fun track(position: Long, state: PlaybackState = PlaybackState.PLAYING, at: Long = 1_000_000) =
        NowPlaying("t", "T", "A", "B", durationMs = 20_000, positionMs = position, positionAtMs = at, state = state)

    @Test
    fun positionAdvancesOnlyWhilePlayingAndClamps() {
        assertEquals(6000, track(4000).positionAt(1_002_000))
        assertEquals(20_000, track(4000).positionAt(1_500_000))
        assertEquals(4000, track(4000, PlaybackState.PAUSED).positionAt(1_030_000))
    }

    @Test
    fun speedScalesPosition() {
        assertEquals(8000, track(4000).copy(speed = 2f).positionAt(1_002_000))
    }

    @Test
    fun fractionIsClampedAndHandlesUnknownDuration() {
        assertEquals(0.2f, track(4000).fraction(1_000_000), 0.0001f)
        assertEquals(0f, track(4000).copy(durationMs = 0).fraction(1_000_000), 0f)
    }

    @Test
    fun pausedIfPlayingFreezesAStoredPlayingTrackOnly() {
        val stored = track(4000)
        val loaded = stored.pausedIfPlaying()
        assertEquals(PlaybackState.PAUSED, loaded.state)
        assertEquals(4000, loaded.positionAt(stored.positionAtMs + 600_000))
        assertEquals(PlaybackState.PAUSED, track(4000, PlaybackState.PAUSED).pausedIfPlaying().state)
        assertEquals(PlaybackState.STOPPED, track(4000, PlaybackState.STOPPED).pausedIfPlaying().state)
    }

    @Test
    fun togglingPlaybackFreezesAndResumes() {
        val paused = track(4000).togglingPlayback(1_002_000)
        assertEquals(PlaybackState.PAUSED, paused.state)
        assertEquals(6000, paused.positionMs)
        assertEquals(1_002_000, paused.positionAtMs)
        val resumed = paused.togglingPlayback(1_012_000)
        assertEquals(PlaybackState.PLAYING, resumed.state)
        assertEquals(6000, resumed.positionMs)
        assertEquals(PlaybackState.STOPPED, track(1, PlaybackState.STOPPED).togglingPlayback(1_002_000).state)
    }

    @Test
    fun jsonRoundTrips() {
        val value = track(4000).copy(artVersion = 7, speed = 1.5f, source = "Spotify")
        assertEquals(value, Json.decodeNowPlaying(Json.encode(value)))
        val lyrics = LyricsFile("t", synced = true, lines = listOf(LyricLine(1000, "a"), LyricLine(2000, "")))
        assertEquals(lyrics, Json.decodeLyrics(Json.encode(lyrics)))
        assertNull(Json.decodeNowPlaying("not json"))
        assertNotNull(Json.decodeLyrics(Json.encode(LyricsFile.none("x"))))
    }
}
