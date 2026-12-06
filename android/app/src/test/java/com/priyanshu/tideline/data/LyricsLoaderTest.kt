package com.priyanshu.tideline.data

import com.priyanshu.tideline.core.LyricLine
import com.priyanshu.tideline.core.LyricsFile
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.PlaybackState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LyricsLoaderTest {
    private val track = NowPlaying("t1", "Slow Tide", "The Band", "", 200_000, 0, 0, PlaybackState.PLAYING)
    private val found = LyricsFile("t1", synced = true, lines = listOf(LyricLine(0, "one")))

    private var current = "t1"
    private var fetches = 0
    private val delivered = mutableListOf<LyricsFile>()

    /** A loader whose lookups fail [failures] times, then find the lyrics. */
    private fun TestScope.loader(failures: Int, answer: LyricsFile = found) = LyricsLoader(
        backgroundScope,
        fetch = { if (fetches++ < failures) LyricsFile.failed(it.trackId) else answer },
        isCurrent = { it == current },
        deliver = { delivered += it },
    )

    /** Runs an hour of virtual time: longer than the whole retry schedule. (advanceUntilIdle skips background work.) */
    private fun TestScope.settle() {
        advanceTimeBy(3_600_000)
        runCurrent()
    }

    @Test fun aTrackWithNoLyricsIsNotAskedAgain() = runTest {
        loader(failures = 0, answer = LyricsFile.none("t1")).load(track)
        settle()
        assertEquals(1, fetches)
        assertEquals(listOf(LyricsFile.none("t1")), delivered)
    }

    @Test fun aFailureIsShownOnceThenRetriedWithGrowingWaits() = runTest {
        loader(failures = 3).load(track)
        runCurrent()
        assertEquals(listOf(LyricsFile.failed("t1")), delivered)
        assertEquals(1, fetches)

        advanceTimeBy(4_999)
        assertEquals("no retry before the first wait is over", 1, fetches)
        advanceTimeBy(2)
        assertEquals(2, fetches)
        advanceTimeBy(14_000)
        assertEquals("the second wait is longer", 2, fetches)
        advanceTimeBy(1_001)
        assertEquals(3, fetches)
        advanceTimeBy(30_001)
        assertEquals(4, fetches)
        assertEquals(listOf(LyricsFile.failed("t1"), found), delivered)

        settle()
        assertEquals("nothing more once it has an answer", 4, fetches)
    }

    @Test fun itGivesUpAfterTheLastWaitInsteadOfLoopingForever() = runTest {
        loader(failures = Int.MAX_VALUE).load(track)
        settle()
        assertEquals(8, fetches)
        assertEquals(listOf(LyricsFile.failed("t1")), delivered)
    }

    @Test fun retriesStopWhenTheTrackChanges() = runTest {
        loader(failures = Int.MAX_VALUE).load(track)
        runCurrent()
        current = "t2"
        settle()
        assertEquals(2, fetches)
        assertEquals(listOf(LyricsFile.failed("t1")), delivered)
    }

    @Test fun ensureAsksAgainOnlyWhenThereIsNoAnswerAndNothingRunning() = runTest {
        val loader = loader(failures = Int.MAX_VALUE)
        loader.ensure(track, found)
        runCurrent()
        assertEquals("an answer is already stored", 0, fetches)

        loader.ensure(track, null)
        runCurrent()
        assertEquals(1, fetches)
        loader.ensure(track, LyricsFile.failed("t1"))
        runCurrent()
        assertEquals("a lookup for this track is already waiting to retry", 1, fetches)

        settle()
        assertEquals(8, fetches)
        loader.ensure(track, LyricsFile.failed("t1"))
        runCurrent()
        assertEquals("after giving up, the next player event starts it again", 9, fetches)
    }

    @Test fun cancelStopsTheRetries() = runTest {
        val loader = loader(failures = Int.MAX_VALUE)
        loader.load(track)
        runCurrent()
        loader.cancel()
        settle()
        assertEquals(1, fetches)
    }

    @Test fun theBackoffNeverGoesBelowFiveSecondsAndEnds() {
        val waits = generateSequence(0) { it + 1 }.map(LyricsBackoff::delayMs).takeWhile { it != null }.filterNotNull().toList()
        assertEquals(7, waits.size)
        assertEquals(5_000L, waits.min())
        assertEquals(waits.sorted(), waits)
        assertNull(LyricsBackoff.delayMs(waits.size))
    }
}
