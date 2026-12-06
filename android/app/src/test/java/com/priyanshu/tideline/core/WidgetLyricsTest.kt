package com.priyanshu.tideline.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetLyricsTest {
    private val track = NowPlaying("t1", "Chaar Din", "Sandeep Brar", "", 200_000, 0, 0, PlaybackState.PLAYING)
    private fun synced(vararg texts: String, id: String = "t1") =
        LyricsFile(id, synced = true, lines = texts.mapIndexed { i, text -> LyricLine(i * 1000L, text) })

    @Test fun sungDropsBlankLinesAndBareNotes() {
        val lines = listOf(LyricLine(0, ""), LyricLine(1, "♪"), LyricLine(2, "  "), LyricLine(3, "ਚਾਰ ਦਿਨ"), LyricLine(4, "Hold it slow"))
        assertEquals(listOf("ਚਾਰ ਦਿਨ", "Hold it slow"), WidgetLyrics.sung(lines).map { it.text })
    }

    @Test fun offWhenSwitchedOffOrNothingPlays() {
        assertEquals(LyricsMode.OFF, WidgetLyrics.mode(false, track, synced("a")))
        assertEquals(LyricsMode.OFF, WidgetLyrics.mode(true, null, synced("a")))
    }

    @Test fun pendingUntilThisTracksLookupIsBack() {
        assertEquals(LyricsMode.PENDING, WidgetLyrics.mode(true, track, null))
        assertEquals(LyricsMode.PENDING, WidgetLyrics.mode(true, track, synced("a", id = "other")))
    }

    @Test fun noneWithoutSyncedWords() {
        assertEquals(LyricsMode.NONE, WidgetLyrics.mode(true, track, LyricsFile.none("t1")))
        assertEquals(LyricsMode.NONE, WidgetLyrics.mode(true, track, synced("", "♪")))
        assertEquals(LyricsMode.NONE, WidgetLyrics.mode(true, track, LyricsFile("t1", synced = false, lines = listOf(LyricLine(0, "plain")))))
    }

    @Test fun failedWhenTheLookupGotNoAnswer() {
        assertEquals(LyricsMode.FAILED, WidgetLyrics.mode(true, track, LyricsFile.failed("t1")))
        assertEquals(LyricsMode.PENDING, WidgetLyrics.mode(true, track, LyricsFile.failed("other")))
        assertEquals(LyricsMode.OFF, WidgetLyrics.mode(false, track, LyricsFile.failed("t1")))
    }

    @Test fun slotTextSaysSoWhenTheLookupFailedAndIsEmptyWhenThereAreNoLyrics() {
        val window = LyricWindow(current = "now")
        assertEquals("now", WidgetLyrics.slotText(LyricsMode.SYNCED, window, "could not load"))
        assertEquals("could not load", WidgetLyrics.slotText(LyricsMode.FAILED, LyricWindow.EMPTY, "could not load"))
        assertNull(WidgetLyrics.slotText(LyricsMode.NONE, window, "could not load"))
        assertNull(WidgetLyrics.slotText(LyricsMode.PENDING, window, "could not load"))
    }

    @Test fun aFailedLookupSurvivesTheStoreFile() {
        assertEquals(LyricsFile.failed("t1"), Json.decodeLyrics(Json.encode(LyricsFile.failed("t1"))))
        assertEquals(false, Json.decodeLyrics(Json.encode(LyricsFile.none("t1")))?.failed)
    }

    @Test fun syncedWhenTheTrackHasTimedWords() {
        assertEquals(LyricsMode.SYNCED, WidgetLyrics.mode(true, track, synced("", "Hold it slow")))
    }

    @Test fun headlineIsTheCurrentLineElseTheNextOne() {
        assertEquals("now", WidgetLyrics.headline(LyricWindow(current = "now", next = listOf("then"))))
        assertEquals("then", WidgetLyrics.headline(LyricWindow(next = listOf("then"))))
        assertNull(WidgetLyrics.headline(LyricWindow.EMPTY))
    }

    @Test fun aGapKeepsTheLastSungLineInsteadOfANote() {
        val lines = WidgetLyrics.sung(listOf(LyricLine(0, "first"), LyricLine(5000, ""), LyricLine(9000, "second")))
        val window = LyricTimeline.window(lines, LyricTimeline.currentIndex(lines, 6000), 3)
        assertEquals("first", window.current)
        assertEquals(listOf("second"), window.next)
    }
}
