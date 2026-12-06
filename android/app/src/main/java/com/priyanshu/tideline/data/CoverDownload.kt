package com.priyanshu.tideline.data

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.net.URL

/** One answer from a cover server: the status, where a redirect points, and the body to read. */
class CoverReply(val status: Int, val location: String?, val body: InputStream?, val close: () -> Unit = {})

/**
 * Downloads a cover from an address the player supplied, which is a server Tideline does not control. So:
 * HTTPS only, at every hop; at most [MAX_REDIRECTS] redirects, each followed by hand and refused when it points
 * at this phone or a private network (a public address must not be able to bounce a request into the home network);
 * at most [MAX_BYTES] of body; and [TOTAL_MS] for the whole thing, not per read.
 *
 * The private-network check is on the name as resolved here. A server that answers differently a moment later
 * (DNS rebinding) is not caught: the connection resolves the name again.
 */
class CoverDownload(
    private val open: (url: String) -> CoverReply = ::openConnection,
    private val resolve: (host: String) -> List<InetAddress> = { InetAddress.getAllByName(it).toList() },
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    /** The image bytes, or null when the download is refused, fails, is too big or takes too long. */
    fun fetch(address: String): ByteArray? {
        val deadline = nowMs() + TOTAL_MS
        var url = address
        for (hop in 0..MAX_REDIRECTS) {
            if (!isHttps(url)) return null
            if (hop > 0 && pointsAtPrivateNetwork(url)) return null
            val reply = runCatching { open(url) }.getOrNull() ?: return null
            try {
                if (reply.status in REDIRECTS) {
                    val next = reply.location ?: return null
                    url = runCatching { URI(url).resolve(next).toString() }.getOrNull() ?: return null
                    continue
                }
                if (reply.status != HttpURLConnection.HTTP_OK) return null
                return read(reply.body ?: return null, deadline)
            } finally {
                runCatching { reply.close() }
            }
        }
        return null
    }

    private fun read(body: InputStream, deadline: Long): ByteArray? = runCatching {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            if (nowMs() > deadline) return null
            val count = body.read(buffer)
            if (count < 0) break
            if (out.size() + count > MAX_BYTES) return null
            out.write(buffer, 0, count)
        }
        out.toByteArray()
    }.getOrNull()

    private fun pointsAtPrivateNetwork(url: String): Boolean {
        val host = runCatching { URI(url).host }.getOrNull() ?: return true
        val addresses = runCatching { resolve(host.removeSurrounding("[", "]")) }.getOrNull()
        // A name that does not resolve cannot be shown to be public, so it is refused.
        return addresses.isNullOrEmpty() || addresses.any(::isPrivate)
    }

    companion object {
        const val MAX_BYTES = 8 * 1024 * 1024
        const val TOTAL_MS = 15_000L
        const val MAX_REDIRECTS = 3
        private val REDIRECTS = setOf(301, 302, 303, 307, 308)

        fun isHttps(url: String): Boolean = runCatching { URI(url).scheme.equals("https", ignoreCase = true) }.getOrDefault(false)

        /** This phone, a home or office network, a link-local or carrier-shared address: never a cover server. */
        fun isPrivate(address: InetAddress): Boolean {
            if (address.isLoopbackAddress || address.isAnyLocalAddress || address.isLinkLocalAddress ||
                address.isSiteLocalAddress || address.isMulticastAddress
            ) {
                return true
            }
            val bytes = address.address
            return when (address) {
                // 100.64.0.0/10, shared by carriers, and 0.0.0.0/8.
                is Inet4Address -> (bytes[0].toInt() and 0xFF) == 0 ||
                    ((bytes[0].toInt() and 0xFF) == 100 && (bytes[1].toInt() and 0xC0) == 64)
                // fc00::/7, the IPv6 private range.
                is Inet6Address -> (bytes[0].toInt() and 0xFE) == 0xFC
                else -> true
            }
        }

        private fun openConnection(url: String): CoverReply {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            // Redirects are followed by fetch(), one checked hop at a time.
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", UserAgent.value)
            val status = connection.responseCode
            val body = if (status == HttpURLConnection.HTTP_OK) connection.inputStream else null
            return CoverReply(status, connection.getHeaderField("Location"), body) { connection.disconnect() }
        }
    }
}
