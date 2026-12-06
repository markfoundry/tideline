package com.priyanshu.tideline.update

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ApkDownloadTest {
    @get:Rule val folder = TemporaryFolder()

    /** A download queue whose answer is whatever [progress] says for the current virtual time. Writes a partial file. */
    private class FakeQueue(private val file: File, private val progress: (elapsedMs: Long) -> DownloadProgress?) : DownloadQueue {
        var removed = mutableListOf<Long>()
        var clock: () -> Long = { 0 }

        override fun enqueue(): Long {
            file.writeText("partial")
            return 7
        }

        override suspend fun query(id: Long): DownloadProgress? = progress(clock())
        override fun remove(id: Long) {
            removed += id
        }
    }

    private val limits = DownloadLimits(pollMs = 400, stallMs = 60_000, overallMs = 15 * 60_000)
    private fun running(done: Long, total: Long = 1000) = DownloadProgress(DownloadState.RUNNING, done, total)

    private fun TestScope.download(file: File, queue: FakeQueue): ApkDownload {
        queue.clock = { currentTime }
        return ApkDownload(queue, file, { currentTime }, limits)
    }

    @Test fun aFinishedDownloadKeepsItsFileAndReportsProgress() = runTest {
        val file = folder.root.resolve("update.apk")
        val queue = FakeQueue(file) { ms -> if (ms < 2_000) running(ms / 2) else DownloadProgress(DownloadState.DONE, 1000, 1000) }
        val percents = mutableListOf<Int>()
        assertEquals(DownloadOutcome.DONE, download(file, queue).run { percents += it })
        assertTrue(file.exists())
        assertTrue(queue.removed.isEmpty())
        assertEquals(0, percents.first())
        assertEquals(percents.sorted(), percents)
    }

    @Test fun aDownloadThatStopsReceivingBytesIsCancelledAndCleanedUp() = runTest {
        val file = folder.root.resolve("update.apk")
        // Bytes arrive for 10 s, then the status stays "running" with no new bytes for ever.
        val queue = FakeQueue(file) { ms -> running(minOf(ms, 10_000) / 100) }
        assertEquals(DownloadOutcome.STALLED, download(file, queue).run { })
        assertEquals(listOf(7L), queue.removed)
        assertFalse("the partial file must go", file.exists())
        assertTrue("gave up about a minute after the last byte, not sooner", currentTime in 70_000..71_000)
    }

    @Test fun aDownloadThatNeverStartsIsCancelledToo() = runTest {
        val file = folder.root.resolve("update.apk")
        val queue = FakeQueue(file) { DownloadProgress(DownloadState.WAITING, 0, -1) }
        assertEquals(DownloadOutcome.STALLED, download(file, queue).run { })
        assertEquals(listOf(7L), queue.removed)
        assertFalse(file.exists())
    }

    @Test fun aSlowTrickleHitsTheOverallLimit() = runTest {
        val file = folder.root.resolve("update.apk")
        // One more byte every poll: never stalled, never done.
        val queue = FakeQueue(file) { ms -> running(ms, total = Long.MAX_VALUE) }
        assertEquals(DownloadOutcome.TIMED_OUT, download(file, queue).run { })
        assertEquals(listOf(7L), queue.removed)
        assertFalse(file.exists())
        assertTrue(currentTime in 900_000..901_000)
    }

    @Test fun aFailedOrVanishedDownloadIsRemovedAndCleanedUp() = runTest {
        for (answer in listOf(DownloadProgress(DownloadState.FAILED, 10, 1000), null)) {
            val file = folder.root.resolve("update-${answer == null}.apk")
            val queue = FakeQueue(file) { answer }
            assertEquals(DownloadOutcome.FAILED, download(file, queue).run { })
            assertEquals(listOf(7L), queue.removed)
            assertFalse(file.exists())
        }
    }

    @Test fun anErrorWhileAskingForProgressStillRemovesTheDownloadAndThePartialFile() = runTest {
        val file = folder.root.resolve("update.apk")
        val queue = FakeQueue(file) { ms -> if (ms < 2_000) running(ms) else throw IllegalStateException("download provider died") }
        val thrown = runCatching { download(file, queue).run { } }.exceptionOrNull()
        assertTrue("the caller still hears about the error", thrown is IllegalStateException)
        assertEquals(listOf(7L), queue.removed)
        assertFalse(file.exists())
    }

    @Test fun cancellingRemovesTheDownloadAndThePartialFile() = runTest {
        val file = folder.root.resolve("update.apk")
        val queue = FakeQueue(file) { ms -> running(ms) }
        val download = download(file, queue)
        val job = launch { download.run { } }
        advanceTimeBy(5_000)
        assertTrue(file.exists())
        job.cancelAndJoin()
        assertEquals(listOf(7L), queue.removed)
        assertFalse(file.exists())
    }
}
