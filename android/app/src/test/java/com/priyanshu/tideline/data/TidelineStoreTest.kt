package com.priyanshu.tideline.data

import com.priyanshu.tideline.core.Json
import com.priyanshu.tideline.core.LyricsFile
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.Executor

class TidelineStoreTest {
    @get:Rule val folder = TemporaryFolder()

    /** Holds the store's writes until the test runs them, like a background thread that has not got to them yet. */
    private class Held : Executor {
        val tasks = ArrayDeque<Runnable>()
        override fun execute(command: Runnable) {
            tasks += command
        }

        fun runAll() {
            while (tasks.isNotEmpty()) tasks.removeFirst().run()
        }
    }

    private fun track(title: String) = NowPlaying("t1", title, "The Band", "", 200_000, 0, 0, PlaybackState.PAUSED)
    private val nowFile get() = File(folder.root, "now.json")
    private val lyricsFile get() = File(folder.root, "lyrics.json")

    @Test fun aChangeIsInMemoryAtOnceAndOnDiskOnlyWhenTheWriterRuns() {
        val held = Held()
        TidelineStore.open(folder.root, held)
        TidelineStore.setNowPlaying(track("one"))
        assertEquals("one", TidelineStore.nowPlaying?.title)
        assertFalse("the caller's thread must not have written the file", nowFile.exists())
        held.runAll()
        assertEquals(track("one"), Json.decodeNowPlaying(nowFile.readText()))
    }

    @Test fun aLateCoverChangesOnlyTheArtOfTheStateAsItIsNow() {
        TidelineStore.open(folder.root, Held())
        TidelineStore.setNowPlaying(track("one").copy(state = PlaybackState.PLAYING))
        // While the cover was being processed the user paused.
        TidelineStore.setNowPlaying(track("one"))
        assertTrue(TidelineStore.setArtVersion("t1", 7))
        assertEquals("the pause must survive the cover", track("one").copy(artVersion = 7), TidelineStore.nowPlaying)
    }

    @Test fun aLateCoverNeverBringsBackAClearedOrReplacedTrack() {
        TidelineStore.open(folder.root, Held())
        TidelineStore.setNowPlaying(track("one"))
        TidelineStore.setNowPlaying(null)
        assertFalse(TidelineStore.setArtVersion("t1", 7))
        assertEquals(null, TidelineStore.nowPlaying)
        val other = track("two").copy(trackId = "t2")
        TidelineStore.setNowPlaying(other)
        assertFalse(TidelineStore.setArtVersion("t1", 7))
        assertEquals(other, TidelineStore.nowPlaying)
    }

    @Test fun writesLandInTheOrderTheyWereMade() {
        val held = Held()
        TidelineStore.open(folder.root, held)
        TidelineStore.setNowPlaying(track("one"))
        TidelineStore.setNowPlaying(track("two"))
        TidelineStore.setLyrics(LyricsFile.none("t1"))
        TidelineStore.setLyrics(null)
        TidelineStore.setNowPlaying(track("three"))
        held.runAll()
        assertEquals("three", Json.decodeNowPlaying(nowFile.readText())?.title)
        assertFalse(lyricsFile.exists())
        assertTrue(folder.root.listFiles().orEmpty().none { it.name.endsWith(AtomicFiles.TEMP_SUFFIX) })
    }

    @Test fun clearingRemovesTheFile() {
        val held = Held()
        TidelineStore.open(folder.root, held)
        TidelineStore.setNowPlaying(track("one"))
        held.runAll()
        TidelineStore.setNowPlaying(null)
        held.runAll()
        assertFalse(nowFile.exists())
    }

    @Test fun aNewProcessReadsWhatWasWritten() {
        val held = Held()
        TidelineStore.open(folder.root, held)
        TidelineStore.setNowPlaying(track("kept").copy(state = PlaybackState.PLAYING))
        held.runAll()
        TidelineStore.setNowPlaying(null) // memory only: the delete is still queued when the "process" restarts
        TidelineStore.open(folder.root, Held())
        assertEquals("kept", TidelineStore.nowPlaying?.title)
        assertEquals("a restarted process cannot know it is still playing", PlaybackState.PAUSED, TidelineStore.nowPlaying?.state)
    }
}
