package com.priyanshu.tideline.data

import com.priyanshu.tideline.core.LyricsFile
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.PlaybackState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.net.SocketTimeoutException

class LyricsRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    private val track = NowPlaying("spotify:track:1", "Slow Tide", "The Band", "Album", 200_000, 0, 0, PlaybackState.PLAYING)
    private val hit = """{"duration": 200, "syncedLyrics": "[00:01.00] one\n[00:05.00] two", "plainLyrics": "one\ntwo"}"""

    /** Answers each request with the next scripted step and records the path that was asked for. */
    private class FakeHttp(vararg steps: () -> HttpReply) : LyricsHttp {
        private val steps = steps.toMutableList()
        val paths = mutableListOf<String>()

        override fun get(url: String): HttpReply {
            paths += url.substringAfter("/api/").substringBefore("?")
            check(steps.isNotEmpty()) { "unexpected request: $url" }
            return steps.removeAt(0)()
        }
    }

    private fun repo(http: LyricsHttp, nowMs: () -> Long = System::currentTimeMillis) = LyricsRepository(folder.root, http, nowMs)
    private fun lookup(repo: LyricsRepository): LyricsFile = runBlocking { repo.lyrics(track) }

    @Test fun foundLyricsAreReturnedAndCached() {
        val http = FakeHttp({ HttpReply(200, hit) })
        val repo = repo(http)
        val file = lookup(repo)
        assertTrue(file.synced)
        assertFalse(file.failed)
        assertEquals(listOf("one", "two"), file.lines.map { it.text })
        assertEquals(file, lookup(repo))
        assertEquals(listOf("get"), http.paths)
    }

    @Test fun aTrackWithoutLyricsIsRememberedAsNone() {
        val http = FakeHttp({ HttpReply(404, "") }, { HttpReply(200, "[]") })
        val repo = repo(http)
        assertEquals(LyricsFile.none(track.trackId), lookup(repo))
        assertEquals(LyricsFile.none(track.trackId), lookup(repo))
        assertEquals(listOf("get", "search"), http.paths)
    }

    @Test fun theRememberedNoneExpiresAfterSixHours() {
        var now = System.currentTimeMillis()
        val http = FakeHttp({ HttpReply(404, "") }, { HttpReply(200, "[]") }, { HttpReply(200, hit) })
        val repo = repo(http) { now }
        assertEquals(LyricsFile.none(track.trackId), lookup(repo))
        now += 7 * 3600 * 1000L
        assertTrue(lookup(repo).synced)
    }

    @Test fun aTimeoutIsAFailureAndIsAskedAgainNextTime() {
        val http = FakeHttp({ throw SocketTimeoutException("timeout") }, { HttpReply(200, hit) })
        val repo = repo(http)
        assertEquals(LyricsFile.failed(track.trackId), lookup(repo))
        assertTrue("a failure must not be cached", lookup(repo).synced)
        assertEquals(listOf("get", "get"), http.paths)
    }

    @Test fun noNetworkIsAFailureNotNoLyrics() {
        val repo = repo(FakeHttp({ throw IOException("Unable to resolve host") }))
        assertEquals(LyricsFile.failed(track.trackId), lookup(repo))
        assertTrue(folder.root.listFiles().orEmpty().isEmpty())
    }

    @Test fun aServerErrorIsAFailureAndSkipsTheSearch() {
        val http = FakeHttp({ HttpReply(503, "") })
        val repo = repo(http)
        assertEquals(LyricsFile.failed(track.trackId), lookup(repo))
        assertEquals(listOf("get"), http.paths)
        assertTrue(folder.root.listFiles().orEmpty().isEmpty())
    }

    @Test fun aServerErrorOnTheSearchIsAFailureToo() {
        val repo = repo(FakeHttp({ HttpReply(404, "") }, { HttpReply(500, "") }))
        assertEquals(LyricsFile.failed(track.trackId), lookup(repo))
        assertTrue(folder.root.listFiles().orEmpty().isEmpty())
    }

    @Test fun anUnreadableBodyIsAFailure() {
        val http = FakeHttp({ HttpReply(200, "<html>gateway</html>") }, { HttpReply(404, "") }, { HttpReply(200, "not json") })
        val repo = repo(http)
        assertEquals(LyricsFile.failed(track.trackId), lookup(repo))
        assertEquals(LyricsFile.failed(track.trackId), lookup(repo))
        assertTrue(folder.root.listFiles().orEmpty().isEmpty())
    }

    @Test fun adsAreNeverLookedUp() {
        val http = FakeHttp()
        assertEquals(LyricsFile.none("spotify:ad:9"), runBlocking { repo(http).lyrics(track.copy(trackId = "spotify:ad:9")) })
        assertTrue(http.paths.isEmpty())
    }
}
