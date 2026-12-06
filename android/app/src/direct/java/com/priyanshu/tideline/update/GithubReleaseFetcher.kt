package com.priyanshu.tideline.update

import java.io.ByteArrayOutputStream
import com.priyanshu.tideline.data.UserAgent
import java.io.IOException
import java.net.HttpURLConnection

/** Talks to GitHub without a token. Blocking: call it off the main thread. */
class GithubReleaseFetcher : ReleaseFetcher {
    override fun fetch(etag: String?): FetchResult {
        val connection = open(LATEST_RELEASE, api = true)
        try {
            if (etag != null) connection.setRequestProperty("If-None-Match", etag)
            val status = connection.responseCode
            val body = if (status == HttpURLConnection.HTTP_OK) connection.inputStream.bufferedReader().use { it.readText() } else ""
            return FetchResult(status, body, connection.getHeaderField("ETag"))
        } finally {
            connection.disconnect()
        }
    }

    /** A small text file from a release, such as SHA256SUMS.txt. */
    fun fetchText(url: String): String {
        val connection = open(url, api = false)
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            connection.inputStream.use { input ->
                while (out.size() < MAX_TEXT_BYTES) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                }
            }
            return out.toString(Charsets.UTF_8.name())
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String, api: Boolean): HttpURLConnection = UserAgent.open(url, TIMEOUT_MS).apply {
        useCaches = false
        if (api) {
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }
    }

    private companion object {
        const val LATEST_RELEASE = "https://api.github.com/repos/markfoundry/tideline/releases/latest"
        const val TIMEOUT_MS = 10_000
        const val MAX_TEXT_BYTES = 64 * 1024
    }
}
