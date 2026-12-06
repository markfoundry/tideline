package com.priyanshu.tideline.media

import com.priyanshu.tideline.core.LyricsFile
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.PlaybackState
import com.priyanshu.tideline.data.TidelineStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.Executor

class ForgetTest {
    @get:Rule val folder = TemporaryFolder()

    private val held = mutableListOf<Runnable>()
    private val later = Executor { held += it }
    private val now = Executor { it.run() }
    private var opened = 0
    private var artCleared = 0
    private var redrawn = 0

    private fun forget(executor: Executor) =
        TrackerHolder.forgetOn(executor, open = { opened += 1 }, clearArt = { artCleared += 1 }, redraw = { redrawn += 1 })

    private fun store(track: Boolean) {
        TidelineStore.open(folder.root, now)
        TidelineStore.setNowPlaying(if (track) NowPlaying("t1", "Slow Tide", "The Band", "", 1000, 0, 0, PlaybackState.PAUSED) else null)
        TidelineStore.setLyrics(if (track) LyricsFile.none("t1") else null)
    }

    @Test fun nothingRunsOnTheCallersThread() {
        store(track = true)
        forget(later)
        assertEquals("the store is not even opened on the caller's thread", 0, opened)
        assertNotNull(TidelineStore.nowPlaying)
        assertEquals(0, artCleared)

        held.forEach(Runnable::run)
        assertEquals(1, opened)
        assertNull(TidelineStore.nowPlaying)
        assertNull(TidelineStore.lyrics)
        assertEquals(1, artCleared)
        assertEquals("the widget is redrawn after the song is dropped", 1, redrawn)
    }

    @Test fun withNothingStoredNothingIsDeletedOrRedrawn() {
        store(track = false)
        forget(now)
        assertEquals(1, opened)
        assertEquals(0, artCleared)
        assertEquals(0, redrawn)
    }
}
