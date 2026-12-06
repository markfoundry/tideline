package com.priyanshu.tideline.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class CoverDownloadTest {
    private val image = ByteArray(2000) { it.toByte() }
    private val public = InetAddress.getByAddress(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34))
    private val home = InetAddress.getByAddress(byteArrayOf(192.toByte(), 168.toByte(), 1, 10))

    /** A web of servers: url to reply. Records every address that was actually asked. */
    private class Web(private val pages: Map<String, () -> CoverReply>) {
        val asked = mutableListOf<String>()
        var closed = 0

        fun open(url: String, timeoutMs: Int): CoverReply {
            asked += url
            val reply = pages.getValue(url)()
            return CoverReply(reply.status, reply.location, reply.body) { closed += 1 }
        }
    }

    private fun ok(bytes: ByteArray = image) = { CoverReply(200, null, ByteArrayInputStream(bytes)) }
    private fun redirect(to: String) = { CoverReply(302, to, null) }

    private fun download(web: Web, hosts: Map<String, InetAddress> = emptyMap(), nowMs: () -> Long = { 0 }) =
        CoverDownload(web::open, { host -> listOfNotNull(hosts[host] ?: public.takeIf { host.endsWith(".example") }) }, nowMs)

    @Test fun anHttpsCoverIsDownloaded() {
        val web = Web(mapOf("https://art.example/a.jpg" to ok()))
        assertArrayEquals(image, download(web).fetch("https://art.example/a.jpg"))
        assertEquals(1, web.closed)
    }

    @Test fun plainHttpIsRefusedWithoutAskingTheServer() {
        val web = Web(mapOf("http://art.example/a.jpg" to ok()))
        assertNull(download(web).fetch("http://art.example/a.jpg"))
        assertTrue(web.asked.isEmpty())
    }

    @Test fun otherSchemesAndRubbishAreRefused() {
        val web = Web(emptyMap())
        for (address in listOf("ftp://art.example/a.jpg", "file:///sdcard/a.jpg", "javascript:alert(1)", "not a url", "")) {
            assertNull(address, download(web).fetch(address))
        }
        assertTrue(web.asked.isEmpty())
    }

    @Test fun aRedirectToAnotherPublicHttpsServerIsFollowed() {
        val web = Web(mapOf("https://art.example/a" to redirect("https://cdn.example/a.jpg"), "https://cdn.example/a.jpg" to ok()))
        assertArrayEquals(image, download(web).fetch("https://art.example/a"))
        assertEquals(listOf("https://art.example/a", "https://cdn.example/a.jpg"), web.asked)
    }

    @Test fun aRelativeRedirectStaysOnTheServer() {
        val web = Web(mapOf("https://art.example/a" to redirect("/b.jpg"), "https://art.example/b.jpg" to ok()))
        assertArrayEquals(image, download(web).fetch("https://art.example/a"))
    }

    @Test fun aRedirectDownToHttpIsRefused() {
        val web = Web(mapOf("https://art.example/a" to redirect("http://cdn.example/a.jpg"), "http://cdn.example/a.jpg" to ok()))
        assertNull(download(web).fetch("https://art.example/a"))
        assertEquals(listOf("https://art.example/a"), web.asked)
    }

    @Test fun aRedirectIntoThePrivateNetworkIsRefused() {
        val targets = mapOf(
            "https://router.lan/admin" to mapOf("router.lan" to home),
            "https://192.168.1.10/admin" to mapOf("192.168.1.10" to home),
            "https://localhost/x" to mapOf("localhost" to InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))),
            "https://[::1]/x" to mapOf("::1" to InetAddress.getByName("::1")),
            "https://unknown.invalid/x" to emptyMap(),
        )
        for ((target, hosts) in targets) {
            val web = Web(mapOf("https://art.example/a" to redirect(target), target to ok()))
            assertNull(target, download(web, hosts).fetch("https://art.example/a"))
            assertEquals("the private address must never be asked: $target", listOf("https://art.example/a"), web.asked)
        }
    }

    @Test fun aNameThatAlsoResolvesToAPrivateAddressIsRefused() {
        val web = Web(mapOf("https://art.example/a" to redirect("https://mixed.test/a.jpg"), "https://mixed.test/a.jpg" to ok()))
        val download = CoverDownload(web::open, { host -> if (host == "mixed.test") listOf(public, home) else listOf(public) })
        assertNull(download.fetch("https://art.example/a"))
    }

    @Test fun aRedirectLoopEnds() {
        val web = Web(mapOf("https://art.example/a" to redirect("https://art.example/b"), "https://art.example/b" to redirect("https://art.example/a")))
        assertNull(download(web).fetch("https://art.example/a"))
        assertEquals(CoverDownload.MAX_REDIRECTS + 1, web.asked.size)
    }

    @Test fun aCoverOverTheSizeLimitIsDropped() {
        val endless = object : InputStream() {
            var served = 0L
            override fun read(): Int = 0
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                served += len
                return len
            }
        }
        val web = Web(mapOf("https://art.example/big" to { CoverReply(200, null, endless) }))
        assertNull(download(web).fetch("https://art.example/big"))
        assertTrue("stopped reading soon after the limit", endless.served <= CoverDownload.MAX_BYTES + 64 * 1024)
        assertEquals(1, web.closed)
    }

    @Test fun aCoverJustUnderTheLimitIsKept() {
        val bytes = ByteArray(CoverDownload.MAX_BYTES)
        val web = Web(mapOf("https://art.example/a" to ok(bytes)))
        assertEquals(CoverDownload.MAX_BYTES, download(web).fetch("https://art.example/a")?.size)
    }

    @Test fun aSlowTrickleHitsTheTotalTimeLimit() {
        var now = 0L
        // One byte every 2 seconds: each read is fast enough for a per-read timeout, the whole is not.
        val trickle = object : InputStream() {
            var served = 0
            override fun read(): Int = 0
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                now += 2_000
                served += 1
                return 1
            }
        }
        val web = Web(mapOf("https://art.example/slow" to { CoverReply(200, null, trickle) }))
        assertNull(download(web, nowMs = { now }).fetch("https://art.example/slow"))
        assertTrue("gave up after about 15 seconds, not never", trickle.served in 7..9)
    }

    @Test fun everyHopGetsOnlyTheTimeThatIsLeftAndNoneStartsAfterTheDeadline() {
        var now = 0L
        val timeouts = mutableListOf<Int>()
        // Each server takes 6 s to answer with a redirect: two fit in 15 s, the third hop must not start.
        val open = { url: String, timeoutMs: Int ->
            timeouts += timeoutMs
            now += 6_000
            CoverReply(302, "https://art.example/next${timeouts.size}", null)
        }
        assertNull(CoverDownload(open, { listOf(public) }, { now }).fetch("https://art.example/a"))
        assertEquals("half of what is left, never more than 10 s", listOf(7_500, 4_500, 1_500), timeouts)
        assertEquals("the deadline passed during the third hop, so there is no fourth", 18_000L, now)
    }

    /** Real sockets and real timeouts: a server on this machine that is slow at every hop and stalls in the body. */
    @Test fun aSlowServerCannotHoldTheDownloadPastTheTotal() {
        ServerSocket(0, 10, InetAddress.getByName("127.0.0.1")).use { server ->
            thread(isDaemon = true) {
                runCatching {
                    while (true) {
                        val socket = server.accept()
                        thread(isDaemon = true) {
                            runCatching {
                                socket.use {
                                    val path = it.getInputStream().bufferedReader().readLine().orEmpty().split(" ").getOrElse(1) { "/" }
                                    val out = it.getOutputStream()
                                    if (path == "/stall") {
                                        out.write("HTTP/1.1 200 OK\r\nContent-Length: 100000\r\n\r\nstart".toByteArray())
                                        out.flush()
                                        Thread.sleep(10_000) // then says nothing more
                                    } else {
                                        Thread.sleep(700) // slow to answer, at every hop
                                        out.write("HTTP/1.1 302 Found\r\nLocation: https://art.example$path/r\r\nContent-Length: 0\r\n\r\n".toByteArray())
                                        out.flush()
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // The addresses are https for the checks; the bytes go to the local server over the real connection code.
            val local = { url: String, timeoutMs: Int ->
                CoverDownload.connect(url.replace("https://art.example", "http://127.0.0.1:${server.localPort}"), timeoutMs)
            }
            for (first in listOf("https://art.example/hop", "https://art.example/stall")) {
                val started = System.nanoTime()
                assertNull(CoverDownload(local, { listOf(public) }, totalMs = 1_000).fetch(first))
                val tookMs = (System.nanoTime() - started) / 1_000_000
                assertTrue("$first took $tookMs ms with a total of 1000 ms", tookMs < 1_250)
            }
        }
    }

    @Test fun anErrorStatusOrANetworkErrorGivesNothing() {
        val web = Web(mapOf("https://art.example/404" to { CoverReply(404, null, null) }, "https://art.example/boom" to { throw java.io.IOException("reset") }))
        assertNull(download(web).fetch("https://art.example/404"))
        assertNull(download(web).fetch("https://art.example/boom"))
    }

    @Test fun privateRanges() {
        fun ip(text: String) = InetAddress.getByName(text)
        for (address in listOf("127.0.0.1", "10.1.2.3", "172.16.0.1", "192.168.0.1", "169.254.1.1", "100.64.0.1", "0.0.0.0", "::1", "fe80::1", "fd00::1")) {
            assertTrue(address, CoverDownload.isPrivate(ip(address)))
        }
        for (address in listOf("93.184.216.34", "8.8.8.8", "100.128.0.1", "2606:4700::1111")) {
            assertFalse(address, CoverDownload.isPrivate(ip(address)))
        }
    }
}
