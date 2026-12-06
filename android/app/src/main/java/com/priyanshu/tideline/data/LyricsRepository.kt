package com.priyanshu.tideline.data

import android.content.Context
import android.util.Log
import com.priyanshu.tideline.core.Json
import com.priyanshu.tideline.core.LrcParser
import com.priyanshu.tideline.core.LyricLine
import com.priyanshu.tideline.core.LyricsFile
import com.priyanshu.tideline.core.NowPlaying
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.roundToInt

/** One answer from the lyrics server. A network error is an exception, not a reply. */
data class HttpReply(val status: Int, val body: String)

/** The one HTTP call the repository makes, so tests can stand in for the network. */
fun interface LyricsHttp {
    fun get(url: String): HttpReply
}

/**
 * Looks lyrics up on LRCLIB (free, no key). Exact match first, then a search filtered by duration, because a
 * plain search can return the wrong album. Real answers (lyrics, or "this track has none") are cached on disk.
 * A lookup that got no answer (offline, timeout, server error, unreadable body) comes back as
 * [LyricsFile.failed] and is never cached, so the caller can try again.
 */
class LyricsRepository(
    private val cacheDir: File,
    private val http: LyricsHttp = UrlConnectionHttp,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    constructor(context: Context) : this(File(context.applicationContext.cacheDir, "lyrics"))

    init {
        cacheDir.mkdirs()
    }

    suspend fun lyrics(track: NowPlaying): LyricsFile {
        if (track.trackId.startsWith("spotify:ad")) return LyricsFile.none(track.trackId)
        readCache(track.trackId)?.let { return it }
        val seconds = (track.durationMs / 1000.0).roundToInt()

        val query = mapOf(
            "track_name" to track.title,
            "artist_name" to track.artist,
            "album_name" to track.album,
            "duration" to seconds.toString(),
        )
        var found = get("get", query)
        if (found is Lookup.Miss) found = search(track, seconds)
        return when (found) {
            is Lookup.Failed -> LyricsFile.failed(track.trackId)
            is Lookup.Miss -> LyricsFile.none(track.trackId).also(::writeCache)
            is Lookup.Hit -> convert(found.item, track.trackId).also(::writeCache)
        }
    }

    private sealed interface Lookup {
        data class Hit(val item: JSONObject) : Lookup
        data object Miss : Lookup
        data object Failed : Lookup
    }

    private suspend fun get(path: String, query: Map<String, String>): Lookup = withContext(Dispatchers.IO) {
        runCatching {
            val (status, body) = request(path, query)
            when (status) {
                404 -> Lookup.Miss
                200 -> Lookup.Hit(JSONObject(body))
                else -> {
                    Log.e(TAG, "LyricsRepository.get: status_code=$status")
                    Lookup.Failed
                }
            }
        }.getOrElse {
            Log.e(TAG, "LyricsRepository.get: ${it.message}")
            Lookup.Failed
        }
    }

    private suspend fun search(track: NowPlaying, seconds: Int): Lookup = withContext(Dispatchers.IO) {
        runCatching {
            val (status, body) = request("search", mapOf("track_name" to track.title, "artist_name" to track.artist))
            if (status != 200) {
                Log.e(TAG, "LyricsRepository.search: status_code=$status")
                return@runCatching Lookup.Failed
            }
            val items = JSONArray(body)
            val close = (0 until items.length()).map(items::getJSONObject)
                .filter { abs(it.optDouble("duration", 0.0).roundToInt() - seconds) <= 2 }
            val pick = close.firstOrNull { it.optString("syncedLyrics").isNotEmpty() }
                ?: close.firstOrNull { it.optString("plainLyrics").isNotEmpty() }
            if (pick != null) Lookup.Hit(pick) else Lookup.Miss
        }.getOrElse {
            Log.e(TAG, "LyricsRepository.search: ${it.message}")
            Lookup.Failed
        }
    }

    private fun request(path: String, query: Map<String, String>): HttpReply {
        val qs = query.entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
        return http.get("https://lrclib.net/api/$path?$qs")
    }

    private fun convert(item: JSONObject, trackId: String): LyricsFile {
        if (item.optBoolean("instrumental", false)) {
            return LyricsFile(trackId, synced = false, instrumental = true, lines = emptyList())
        }
        val synced = LrcParser.parse(item.optString("syncedLyrics"))
        if (synced.isNotEmpty()) return LyricsFile(trackId, synced = true, lines = synced)
        val plain = item.optString("plainLyrics").lines().filter { it.isNotBlank() }.map { LyricLine(0, it) }
        return LyricsFile(trackId, synced = false, lines = plain)
    }

    private fun cacheFile(trackId: String) = File(cacheDir, trackId.map { if (it.isLetterOrDigit()) it else '_' }.joinToString("") + ".json")

    private fun readCache(trackId: String): LyricsFile? {
        val file = cacheFile(trackId).takeIf { it.exists() } ?: return null
        val cached = Json.decodeLyrics(file.readText())?.takeIf { !it.failed } ?: return null
        val isMiss = cached.lines.isEmpty() && !cached.instrumental
        if (isMiss && nowMs() - file.lastModified() > MISS_TTL_MS) return null
        return cached
    }

    private fun writeCache(file: LyricsFile) {
        runCatching { cacheFile(file.trackId).writeText(Json.encode(file)) }
    }

    /** Debug and tests: put lyrics straight into the cache so no network is needed. */
    fun seedCache(file: LyricsFile) = writeCache(file)

    private companion object {
        const val TAG = "Tideline"
        const val MISS_TTL_MS = 6 * 3600 * 1000L
    }
}

/** The real network: 10 s to connect, 10 s to read. */
private object UrlConnectionHttp : LyricsHttp {
    override fun get(url: String): HttpReply {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("User-Agent", UserAgent.value)
        connection.setRequestProperty("Accept", "application/json")
        return try {
            val status = connection.responseCode
            val body = if (status == 200) connection.inputStream.bufferedReader().use { it.readText() } else ""
            HttpReply(status, body)
        } finally {
            connection.disconnect()
        }
    }
}
