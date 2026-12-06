package com.priyanshu.tideline.ui

import org.junit.Assert.assertTrue
import org.junit.Test

/** Google Play checks that the in-app disclosure says what is accessed and why. These words must stay in it. */
class DisclosureTest {
    private fun text(disclosure: Disclosure) = disclosure.paragraphs.joinToString(" ")

    @Test
    fun notificationAccessSaysWhatIsReadWhereItGoesAndHowToUndo() {
        val text = text(Disclosure.NOTIFICATION_ACCESS)
        for (part in listOf("title, artist, album and length", "LRCLIB", "does not read, keep or send your other notifications", "switch it off", "Any player")) {
            assertTrue("missing: $part", text.contains(part))
        }
    }

    @Test
    fun overlaySaysItOnlyDrawsTheLyricLine() {
        val text = text(Disclosure.OVERLAY)
        for (part in listOf("one line of lyrics", "does not read, record or capture", "take the permission back")) {
            assertTrue("missing: $part", text.contains(part))
        }
    }

    @Test
    fun bothAskForTheSettingsPageInPlainWords() {
        for (disclosure in Disclosure.entries) {
            assertTrue(disclosure.title.isNotBlank())
            assertTrue(text(disclosure).contains("On the next screen"))
        }
    }
}
