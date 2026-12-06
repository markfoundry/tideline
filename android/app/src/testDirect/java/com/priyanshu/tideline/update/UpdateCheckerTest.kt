package com.priyanshu.tideline.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Everything here runs against a scripted fetcher: no test touches the network. */
class UpdateCheckerTest {
    private val day = UpdateChecker.MINIMUM_INTERVAL_MS
    private val t0 = 1_700_000_000_000L

    private fun release(tag: String = "v0.2.0"): String {
        val base = "https://github.com/markfoundry/tideline/releases/download/$tag"
        return """{"tag_name":"$tag","html_url":"https://github.com/markfoundry/tideline/releases/tag/$tag","draft":false,"prerelease":false,""" +
            """"assets":[{"name":"TidelineAndroid-0.2.0.apk","browser_download_url":"$base/TidelineAndroid-0.2.0.apk"}]}"""
    }

    private class MemoryStore : UpdateStore {
        override var etag: String? = null
        override var body: String? = null
        override var lastCheckMs: Long? = null
    }

    private sealed interface Step {
        class Reply(val status: Int, val body: String = "", val etag: String? = null) : Step
        data object Offline : Step
    }

    private class Script(vararg steps: Step) : ReleaseFetcher {
        private val queue = steps.toMutableList()
        val sentEtags = mutableListOf<String?>()

        override fun fetch(etag: String?): FetchResult {
            sentEtags += etag
            check(queue.isNotEmpty()) { "unexpected extra request" }
            return when (val step = queue.removeAt(0)) {
                is Step.Reply -> FetchResult(step.status, step.body, step.etag)
                Step.Offline -> throw IOException("offline")
            }
        }
    }

    private fun checker(current: String, script: Script, store: MemoryStore = MemoryStore(), now: Long = t0) =
        UpdateChecker(current, store, script) { now }

    @Test
    fun firstCheckSendsNoETagAndStoresTheAnswer() {
        val script = Script(Step.Reply(200, release(), "W/\"abc\""))
        val store = MemoryStore()
        val result = checker("0.1.0", script, store).check()
        assertTrue(result is UpdateStatus.Available)
        assertEquals(listOf<String?>(null), script.sentEtags)
        assertEquals("W/\"abc\"", store.etag)
        assertEquals(release(), store.body)
        assertEquals(t0, store.lastCheckMs)
    }

    @Test
    fun secondCheckSendsETagAndAnswers304FromTheCache() {
        val script = Script(Step.Reply(200, release(), "W/\"abc\""), Step.Reply(304))
        val store = MemoryStore()
        val checker = checker("0.1.0", script, store)
        val first = checker.check()
        val second = checker.check()
        assertEquals(first, second)
        assertTrue(second is UpdateStatus.Available)
        assertEquals(listOf(null, "W/\"abc\""), script.sentEtags)
        assertEquals("W/\"abc\"", store.etag)
    }

    @Test
    fun cachedAnswerIsReEvaluatedForTheVersionNowRunning() {
        val store = MemoryStore().apply { etag = "e1"; body = release() }
        val result = checker("0.2.0", Script(Step.Reply(304)), store).check()
        assertEquals(UpdateStatus.UpToDate, result)
    }

    @Test
    fun an304WithoutACachedAnswerIsUnknownAndNoETagIsSentWithoutOne() {
        val script = Script(Step.Reply(304))
        val store = MemoryStore().apply { etag = "orphan" }
        assertEquals(UpdateStatus.Unknown, checker("0.1.0", script, store).check())
        assertEquals(listOf<String?>(null), script.sentEtags)
    }

    @Test
    fun noReleasePublishedYetIsUpToDate() {
        val store = MemoryStore()
        assertEquals(UpdateStatus.UpToDate, checker("0.1.0", Script(Step.Reply(404, """{"message":"Not Found"}""")), store).check())
        assertEquals(t0, store.lastCheckMs)
    }

    @Test
    fun rateLimitAndServerErrorsAreUnknownButCounted() {
        listOf(403, 429, 500, 503).forEach { status ->
            val store = MemoryStore()
            assertEquals("status $status", UpdateStatus.Unknown, checker("0.1.0", Script(Step.Reply(status, "{}")), store).check())
            assertEquals("status $status counts as checked", t0, store.lastCheckMs)
        }
    }

    @Test
    fun offlineIsUnknownAndLeavesTheNextOpenFree() {
        val store = MemoryStore()
        assertEquals(UpdateStatus.Unknown, checker("0.1.0", Script(Step.Offline), store).check())
        assertNull(store.lastCheckMs)
        assertNull(store.body)
    }

    @Test
    fun garbageBodyOn200IsUnknownAndDoesNotPoisonTheCache() {
        val store = MemoryStore()
        assertEquals(UpdateStatus.Unknown, checker("0.1.0", Script(Step.Reply(200, "<html>", "e")), store).check())
        assertNull(store.etag)
        assertNull(store.body)
    }

    @Test
    fun anUnparsableRunningVersionIsUnknownWithoutAskingTheNetwork() {
        val script = Script()
        assertEquals(UpdateStatus.Unknown, checker("dev", script).check())
        assertTrue(script.sentEtags.isEmpty())
    }

    @Test
    fun throttleWindow() {
        assertEquals(86_400_000L, day)
        assertTrue(UpdateChecker.isDue(null, t0))
        assertFalse(UpdateChecker.isDue(t0, t0))
        assertFalse(UpdateChecker.isDue(t0, t0 + day - 1))
        assertTrue(UpdateChecker.isDue(t0, t0 + day))
        assertTrue("a clock set back must not block checks", UpdateChecker.isDue(t0, t0 - 60_000))
    }

    @Test
    fun automaticCheckSkipsWhenDisabledOrRecent() {
        val script = Script()
        val store = MemoryStore()
        val checker = checker("0.1.0", script, store)
        assertNull(checker.checkIfDue(enabled = false))
        store.lastCheckMs = t0 - 3_600_000
        assertNull(checker.checkIfDue(enabled = true))
        assertTrue("no request when the switch is off or the last check was an hour ago", script.sentEtags.isEmpty())
    }

    @Test
    fun automaticCheckRunsOnceADayHasPassed() {
        val script = Script(Step.Reply(200, release(), "e"))
        val store = MemoryStore().apply { lastCheckMs = t0 - 25 * 3_600_000 }
        val checker = checker("0.1.0", script, store)
        assertTrue(checker.checkIfDue(enabled = true) is UpdateStatus.Available)
        assertEquals(1, script.sentEtags.size)
        assertEquals(t0, store.lastCheckMs)
        assertNull("checked just now", checker.checkIfDue(enabled = true))
    }

    @Test
    fun manualCheckIgnoresTheThrottle() {
        val script = Script(Step.Reply(200, release(), "e"))
        val store = MemoryStore().apply { lastCheckMs = t0 }
        checker("0.1.0", script, store).check()
        assertEquals(1, script.sentEtags.size)
    }

    @Test
    fun cachedStatusNeedsNoNetworkAndFollowsTheRunningVersion() {
        val script = Script()
        val store = MemoryStore().apply { etag = "e"; body = release() }
        assertTrue(checker("0.1.0", script, store).cachedStatus() is UpdateStatus.Available)
        assertEquals(UpdateStatus.UpToDate, checker("0.2.0", script, store).cachedStatus())
        assertNull(checker("0.1.0", script, MemoryStore()).cachedStatus())
        assertTrue(script.sentEtags.isEmpty())
    }
}
