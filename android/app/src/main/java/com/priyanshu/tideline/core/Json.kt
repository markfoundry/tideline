package com.priyanshu.tideline.core

import org.json.JSONArray
import org.json.JSONObject

/** JSON for the files shared between the media tracker and the widget. Uses org.json (built into Android). */
object Json {
    fun encode(value: NowPlaying): String = JSONObject()
        .put("trackId", value.trackId)
        .put("title", value.title)
        .put("artist", value.artist)
        .put("album", value.album)
        .put("durationMs", value.durationMs)
        .put("positionMs", value.positionMs)
        .put("positionAtMs", value.positionAtMs)
        .put("state", value.state.name.lowercase())
        .put("speed", value.speed.toDouble())
        .put("source", value.source)
        .put("sourcePackage", value.sourcePackage)
        .put("artVersion", value.artVersion)
        .toString()

    fun decodeNowPlaying(text: String): NowPlaying? = runCatching {
        val o = JSONObject(text)
        NowPlaying(
            trackId = o.getString("trackId"),
            title = o.getString("title"),
            artist = o.getString("artist"),
            album = o.optString("album"),
            durationMs = o.getLong("durationMs"),
            positionMs = o.getLong("positionMs"),
            positionAtMs = o.getLong("positionAtMs"),
            state = PlaybackState.valueOf(o.getString("state").uppercase()),
            speed = o.optDouble("speed", 1.0).toFloat(),
            source = o.optString("source"),
            sourcePackage = o.optString("sourcePackage"),
            artVersion = o.optLong("artVersion", 0),
        )
    }.getOrNull()

    fun encode(value: LyricsFile): String = JSONObject()
        .put("trackId", value.trackId)
        .put("synced", value.synced)
        .put("instrumental", value.instrumental)
        .put("failed", value.failed)
        .put(
            "lines",
            JSONArray().also { array ->
                value.lines.forEach { array.put(JSONObject().put("startMs", it.startMs).put("text", it.text)) }
            },
        )
        .toString()

    fun decodeLyrics(text: String): LyricsFile? = runCatching {
        val o = JSONObject(text)
        val array = o.getJSONArray("lines")
        LyricsFile(
            trackId = o.getString("trackId"),
            synced = o.getBoolean("synced"),
            instrumental = o.optBoolean("instrumental", false),
            lines = (0 until array.length()).map { i ->
                val line = array.getJSONObject(i)
                LyricLine(line.getLong("startMs"), line.getString("text"))
            },
            failed = o.optBoolean("failed", false),
        )
    }.getOrNull()
}
