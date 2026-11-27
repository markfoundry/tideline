package com.priyanshu.tideline.core

/**
 * Parses LRC text (`[mm:ss.xx] line`). Handles several timestamps on one line, `[mm:ss]`, three-digit
 * fractions, and skips metadata tags such as `[ar:Artist]`.
 */
object LrcParser {
    fun parse(text: String): List<LyricLine> {
        val lines = mutableListOf<LyricLine>()
        for (raw in text.lineSequence()) {
            var rest = raw
            val stamps = mutableListOf<Long>()
            while (rest.startsWith("[")) {
                val close = rest.indexOf(']')
                if (close < 0) break
                val ms = timestampMs(rest.substring(1, close))
                rest = rest.substring(close + 1)
                if (ms != null) stamps += ms else if (stamps.isEmpty()) break
            }
            if (stamps.isEmpty()) continue
            val content = rest.trim()
            stamps.forEach { lines += LyricLine(it, content) }
        }
        return lines.sortedBy { it.startMs }
    }

    /** `mm:ss`, `mm:ss.x`, `mm:ss.xx` or `mm:ss.xxx`. Null for metadata tags. */
    internal fun timestampMs(tag: String): Long? {
        val parts = tag.split(':')
        if (parts.size != 2) return null
        val minutes = parts[0].toLongOrNull() ?: return null
        val secParts = parts[1].split('.')
        if (secParts.size !in 1..2) return null
        val seconds = secParts[0].toLongOrNull() ?: return null
        if (seconds >= 100) return null
        var fraction = 0L
        if (secParts.size == 2) {
            val digits = secParts[1].take(3)
            val value = digits.toLongOrNull() ?: return null
            fraction = value * when (digits.length) { 1 -> 100; 2 -> 10; else -> 1 }
        }
        return (minutes * 60 + seconds) * 1000 + fraction
    }
}
