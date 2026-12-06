package com.priyanshu.tideline.data

import com.priyanshu.tideline.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class UserAgentTest {
    /** Makes a real request to a one-shot server on this machine and returns the User-Agent header it received. */
    private fun headerReceivedFor(request: (url: String) -> Unit): String? {
        var received: String? = null
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            val serving = thread {
                server.accept().use { socket ->
                    val lines = socket.getInputStream().bufferedReader()
                    while (true) {
                        val line = lines.readLine()
                        if (line.isNullOrEmpty()) break
                        if (line.startsWith("User-Agent:", ignoreCase = true)) received = line.substringAfter(":").trim()
                    }
                    socket.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                    socket.getOutputStream().flush()
                }
            }
            request("http://127.0.0.1:${server.localPort}/cover.jpg")
            serving.join(5_000)
        }
        return received
    }

    @Test
    fun aRealRequestCarriesTheAppItsVersionAndWhereToReachItsMaker() {
        val received = headerReceivedFor { url ->
            val connection = UserAgent.open(url)
            assertEquals(200, connection.responseCode)
            connection.disconnect()
        }
        assertEquals("Tideline/${BuildConfig.VERSION_NAME} (https://github.com/markfoundry/tideline)", received)
    }

    /** One place opens connections, so "every request" in the privacy policy is true by construction. */
    @Test
    fun noConnectionIsOpenedAnywhereElse() {
        val opened = File("src").walkTopDown()
            .filter { it.extension == "kt" && it.path.split(File.separatorChar).none { part -> part.startsWith("test") } }
            .flatMap { file -> file.readLines().filter { "openConnection(" in it || "URLConnection()" in it }.map { "${file.name}: ${it.trim()}" } }
            .toList()
        assertEquals(
            listOf("UserAgent.kt: fun open(url: String, timeoutMs: Int = 10_000): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {"),
            opened,
        )
    }
}
