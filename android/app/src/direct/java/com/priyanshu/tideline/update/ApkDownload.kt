package com.priyanshu.tideline.update

import kotlinx.coroutines.delay
import java.io.File

enum class DownloadState { WAITING, RUNNING, DONE, FAILED }

data class DownloadProgress(val state: DownloadState, val doneBytes: Long, val totalBytes: Long)

/** The system DownloadManager, reduced to what the updater uses, so tests can stand in for it. */
interface DownloadQueue {
    fun enqueue(): Long

    /** Null when the download is gone. */
    suspend fun query(id: Long): DownloadProgress?

    /** Cancels the download and deletes whatever it wrote. */
    fun remove(id: Long)
}

enum class DownloadOutcome { DONE, FAILED, STALLED, TIMED_OUT }

/** [stallMs]: longest time without a single new byte. [overallMs]: longest time for the whole download. */
data class DownloadLimits(val pollMs: Long = 400, val stallMs: Long = 60_000, val overallMs: Long = 15 * 60_000)

/**
 * Runs one download to the end. Anything but success (failure, no new bytes for [DownloadLimits.stallMs], longer
 * than [DownloadLimits.overallMs] in total, the caller cancelling, or the queue throwing) removes the download from the queue and
 * deletes the partial [file], so a stuck download never lingers and a half-written APK is never left behind.
 */
class ApkDownload(
    private val queue: DownloadQueue,
    private val file: File,
    private val nowMs: () -> Long,
    private val limits: DownloadLimits = DownloadLimits(),
) {
    /** [onPercent] gets 0..100, or -1 while the size is not known. */
    suspend fun run(onPercent: (Int) -> Unit): DownloadOutcome {
        val id = queue.enqueue()
        val startedAt = nowMs()
        var lastBytes = -1L
        var lastProgressAt = startedAt
        try {
            while (true) {
                val progress = queue.query(id)
                val now = nowMs()
                when (progress?.state) {
                    DownloadState.DONE -> return DownloadOutcome.DONE
                    null, DownloadState.FAILED -> return abandon(id, DownloadOutcome.FAILED)
                    DownloadState.RUNNING -> {
                        onPercent(if (progress.totalBytes > 0) (progress.doneBytes * 100 / progress.totalBytes).toInt() else -1)
                        if (progress.doneBytes > lastBytes) {
                            lastBytes = progress.doneBytes
                            lastProgressAt = now
                        }
                    }
                    DownloadState.WAITING -> Unit
                }
                if (now - lastProgressAt >= limits.stallMs) return abandon(id, DownloadOutcome.STALLED)
                if (now - startedAt >= limits.overallMs) return abandon(id, DownloadOutcome.TIMED_OUT)
                delay(limits.pollMs)
            }
        } catch (e: Throwable) {
            // Cancelled by the caller, or the queue itself threw (the system download provider can): either way the
            // download must not keep running behind an error message, with its partial file left on disk.
            abandon(id, DownloadOutcome.FAILED)
            throw e
        }
    }

    private fun abandon(id: Long, outcome: DownloadOutcome): DownloadOutcome {
        runCatching { queue.remove(id) }
        file.delete()
        return outcome
    }
}
