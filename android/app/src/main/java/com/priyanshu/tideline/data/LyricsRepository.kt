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

/**
 * Looks lyrics up on LRCLIB (free, no key). Exact match first, then a search filtered by duration, because a
 * plain search can return the wrong album. Results are cached on disk.
 */
class LyricsRepository(context: Context) {
    private val cacheDir = File(context.applicationContext.cacheDir, "lyrics").apply { mkdirs() }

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
            is Lookup.Failed -> LyricsFile.none(track.trackId)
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
                else -> Lookup.Failed
            }
        }.getOrElse {
            Log.e(TAG, "LyricsRepository.get: ${it.message}")
            Lookup.Failed
        }
    }

    private suspend fun search(track: NowPlaying, seconds: Int): Lookup = withContext(Dispatchers.IO) {
        runCatching {
            val (status, body) = request("search", mapOf("track_name" to track.title, "artist_name" to track.artist))
            if (status != 200) return@runCatching Lookup.Failed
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

    private fun request(path: String, query: Map<String, String>): Pair<Int, String> {
        val qs = query.entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
        val connection = URL("https://lrclib.net/api/$path?$qs").openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("User-Agent", UserAgent.value)
        connection.setRequestProperty("Accept", "application/json")
        return try {
            val status = connection.responseCode
            val body = if (status == 200) connection.inputStream.bufferedReader().use { it.readText() } else ""
            status to body
        } finally {
            connection.disconnect()
        }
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
        val cached = Json.decodeLyrics(file.readText()) ?: return null
        val isMiss = cached.lines.isEmpty() && !cached.instrumental
        if (isMiss && System.currentTimeMillis() - file.lastModified() > MISS_TTL_MS) return null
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
