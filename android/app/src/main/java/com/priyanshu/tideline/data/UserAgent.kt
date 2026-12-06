package com.priyanshu.tideline.data

import com.priyanshu.tideline.BuildConfig
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sent with every request Tideline makes (lyrics, covers, and the update check of the GitHub build): the app, its
 * version and where to reach its maker, as LRCLIB asks. Every connection is opened by [open], so none can go out
 * without it; UserAgentTest reads the header a real request carries and fails on a connection opened elsewhere.
 */
object UserAgent {
    val value = "Tideline/${BuildConfig.VERSION_NAME} (https://github.com/markfoundry/tideline)"

    /** A connection to [url] with the User-Agent set and [timeoutMs] to connect and for each read. */
    fun open(url: String, timeoutMs: Int = 10_000): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = timeoutMs
        readTimeout = timeoutMs
        setRequestProperty("User-Agent", value)
    }
}
