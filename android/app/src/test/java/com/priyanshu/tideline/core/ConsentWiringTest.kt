package com.priyanshu.tideline.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * ConsentTest proves the rule. This proves the rule is the one in use: the code that looks lyrics up, draws them or
 * downloads a cover reads the consented value, never the bare Show lyrics switch. MediaTracker needs a running
 * Android to build, so the sources are read instead.
 */
class ConsentWiringTest {
    private val sources = File("src").walkTopDown()
        .filter { it.extension == "kt" && it.path.split(File.separatorChar).none { part -> part.startsWith("test") } }
        .toList()

    private fun source(name: String) = sources.single { it.name == name }.readText()

    @Test
    fun onlyTheSwitchItselfReadsTheBareLyricsSetting() {
        val readers = sources.filter { "Prefs.lyricsEnabled(" in it.readText() || "lyricsEnabled(context)" in it.readText() }.map { it.name }.sorted()
        // Prefs defines it, the settings screen shows the switch, the widget bubble flips it (after consent).
        assertEquals(listOf("Actions.kt", "MainActivity.kt", "Prefs.kt"), readers)
    }

    @Test
    fun everyLyricsLookupInTheTrackerAsksForConsent() {
        val tracker = source("MediaTracker.kt")
        val lookups = tracker.lines().filter { "lyricsLoader.ensure(" in it || "lyricsLoader.load(" in it }
        assertTrue("the tracker starts lyric lookups somewhere", lookups.isNotEmpty())
        val guards = Regex("""Prefs\.lyricsActive\(app\)""").findAll(tracker).count()
        assertTrue("fewer consent checks ($guards) than lookups (${lookups.size})", guards >= lookups.size)
    }

    @Test
    fun theCoverIsDownloadedOnlyBehindTheConsentCheck() {
        val tracker = source("MediaTracker.kt")
        assertEquals("one place downloads covers", 1, Regex("""coverDownload\.fetch\(""").findAll(tracker).count())
        val guard = tracker.indexOf("if (!Consent.coverDownload(Prefs.disclosureAccepted(app))) return null")
        val fetch = tracker.indexOf("coverDownload.fetch(")
        assertTrue("the consent check is missing", guard >= 0)
        assertTrue("the download comes before the consent check", guard < fetch)
        assertTrue("the check and the download are not in the same function", "\n    }" !in tracker.substring(guard, fetch))
    }
}
