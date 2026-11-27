package com.priyanshu.tideline.core

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcParserTest {
    @Test
    fun parsesTimestampsAndText() {
        val lines = LrcParser.parse("[00:07.14] First line\n[01:02.5] Second\n[10:00] Third")
        assertEquals(
            listOf(LyricLine(7140, "First line"), LyricLine(62500, "Second"), LyricLine(600_000, "Third")),
            lines,
        )
    }

    @Test
    fun threeDigitFractionAndMultipleStamps() {
        assertEquals(
            listOf(LyricLine(1123, "Chorus"), LyricLine(30000, "Chorus")),
            LrcParser.parse("[00:01.123][00:30.00] Chorus"),
        )
    }

    @Test
    fun skipsMetadataAndGarbage() {
        val text = "[ar:Someone]\n[ti:Title]\n[length: 03:48]\nno stamp here\n[00:05.00] Real"
        assertEquals(listOf(LyricLine(5000, "Real")), LrcParser.parse(text))
    }

    @Test
    fun keepsBlankInstrumentalLinesAndSorts() {
        val lines = LrcParser.parse("[00:20.00] B\n[00:10.00]\n[00:05.00] A")
        assertEquals(listOf(5000L, 10000L, 20000L), lines.map { it.startMs })
        assertEquals("", lines[1].text)
    }

    @Test
    fun handlesCrlf() {
        assertEquals(2, LrcParser.parse("[00:01.00] A\r\n[00:02.00] B\r\n").size)
    }
}
