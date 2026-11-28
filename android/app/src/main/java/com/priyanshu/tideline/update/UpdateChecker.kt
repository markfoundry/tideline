package com.priyanshu.tideline.update

import java.io.IOException

class FetchResult(val status: Int, val body: String, val etag: String?)

/** Asks GitHub for the latest release, sending [etag] as If-None-Match when there is one. Throws IOException when offline. */
fun interface ReleaseFetcher {
    @Throws(IOException::class)
    fun fetch(etag: String?): FetchResult
}

/** Where the check keeps its state between launches (SharedPreferences in the app). */
interface UpdateStore {
    var etag: String?

    /** The raw release JSON that goes with [etag]. */
    var body: String?

    /** Epoch milliseconds of the last answer from GitHub, null if there never was one. */
    var lastCheckMs: Long?
}

class UpdateChecker(
    private val currentVersion: String,
    private val store: UpdateStore,
    private val fetcher: ReleaseFetcher,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** What the last answer from GitHub means for the version running now, without any network. */
    fun cachedStatus(): UpdateStatus? {
        val current = SemVer.parse(currentVersion) ?: return null
        return store.body?.let(ReleaseInfo::parse)?.status(current)
    }

    /** The automatic check: nothing happens when it is switched off or ran within the last day. */
    fun checkIfDue(enabled: Boolean): UpdateStatus? = if (enabled && isDue(store.lastCheckMs, clock())) check() else null

    /**
     * Asks GitHub for the latest release. 404 means nothing is published yet, so there is nothing newer. A request
     * that fails to reach GitHub leaves the last-check time alone, so the next launch tries again.
     */
    fun check(): UpdateStatus {
        val current = SemVer.parse(currentVersion) ?: return UpdateStatus.Unknown
        // An ETag is only worth sending with the answer it belongs to, because a 304 needs that answer.
        val etag = store.etag?.takeIf { store.body != null }
        val result = try {
            fetcher.fetch(etag)
        } catch (_: IOException) {
            return UpdateStatus.Unknown
        }
        store.lastCheckMs = clock()

        return when (result.status) {
            200 -> {
                val release = ReleaseInfo.parse(result.body) ?: return UpdateStatus.Unknown
                store.etag = result.etag
                store.body = if (result.etag != null) result.body else null
                release.status(current)
            }
            304 -> store.body?.let(ReleaseInfo::parse)?.status(current) ?: UpdateStatus.Unknown
            404 -> UpdateStatus.UpToDate
            else -> UpdateStatus.Unknown
        }
    }

    companion object {
        const val MINIMUM_INTERVAL_MS = 24L * 60 * 60 * 1000

        /** True when no check has happened for a day. A clock that moved backwards counts as due. */
        fun isDue(lastCheckMs: Long?, nowMs: Long, intervalMs: Long = MINIMUM_INTERVAL_MS): Boolean =
            lastCheckMs == null || nowMs < lastCheckMs || nowMs - lastCheckMs >= intervalMs
    }
}
