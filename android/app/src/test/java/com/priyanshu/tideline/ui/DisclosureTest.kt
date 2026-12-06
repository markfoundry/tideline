package com.priyanshu.tideline.ui

import com.priyanshu.tideline.AppStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Google Play checks that the in-app disclosure says what is accessed and why, and it must be true. These tests
 * hold the dialog to what the code does: what is read, and every network request. The request that differs per
 * build (the GitHub update check) is checked in DisclosureNetworkTest, one per flavour.
 */
class DisclosureTest {
    private fun text(disclosure: Disclosure) = disclosure.paragraphs.joinToString(" ") { AppStrings.text(it) }
    private val access = text(Disclosure.NOTIFICATION_ACCESS)

    @Test
    fun notificationAccessNamesEverythingThatIsReadFromThePlayer() {
        // MediaTracker.refresh reads these from the media session.
        for (part in listOf("title, artist, album and length", "where it is in the song", "cover picture", "name of the player", "play, pause, next and previous")) {
            assertTrue("missing: $part", access.contains(part))
        }
        assertTrue(access.contains("does not read, keep or send your other notifications"))
    }

    @Test
    fun notificationAccessNamesTheLyricsLookupAndTheCoverDownload() {
        // LyricsRepository sends exactly these four fields to LRCLIB, and only with Show lyrics on.
        assertTrue(access.contains("title, artist, album and length of the song are sent to the lyrics service LRCLIB (lrclib.net)"))
        assertTrue(access.contains("only while Show lyrics is on"))
        // MediaTracker.artBitmap downloads a cover when the player gives an address, whatever the lyrics switch says.
        assertTrue(access.contains("downloads the picture from that address"))
    }

    @Test
    fun itMakesNoPromiseTheCodeDoesNotKeep() {
        for (claim in listOf("Nothing else leaves your phone", "nothing is sent at all", "nothing leaves your phone")) {
            assertFalse("an absolute claim the cover download makes false: $claim", access.contains(claim, ignoreCase = true))
        }
        assertTrue("the list of requests must end by saying it is complete", access.contains("makes no other network requests"))
    }

    @Test
    fun notificationAccessSaysHowToUndoItAndWhichPlayersAreFollowed() {
        for (part in listOf("switch it off", "Any player", "Only Spotify is followed")) {
            assertTrue("missing: $part", access.contains(part))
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
    fun theOnesThatOpenASettingsPageSayIt() {
        for (disclosure in listOf(Disclosure.NOTIFICATION_ACCESS, Disclosure.OVERLAY)) {
            assertTrue(AppStrings.text(disclosure.title).isNotBlank())
            assertTrue(text(disclosure).contains("On the next screen"))
        }
    }

    @Test
    fun theLookupsPromptListsTheSameRequestsButPromisesNoNextScreen() {
        // Shown when access was switched on in Android's settings: Continue opens nothing, it only allows the lookups.
        val lookups = text(Disclosure.LOOKUPS)
        assertTrue(AppStrings.text(Disclosure.LOOKUPS.title).isNotBlank())
        assertFalse(lookups.contains("next screen"))
        assertEquals("everything but the last paragraph is the access disclosure",
            Disclosure.NOTIFICATION_ACCESS.paragraphs.dropLast(1), Disclosure.LOOKUPS.paragraphs.dropLast(1))
        for (part in listOf("Notification access is already on", "Not now keeps them off", "To switch notification access off")) {
            assertTrue("missing: $part", lookups.contains(part))
        }
    }
}
