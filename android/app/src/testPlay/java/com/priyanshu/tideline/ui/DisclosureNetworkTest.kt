package com.priyanshu.tideline.ui

import com.priyanshu.tideline.AppStrings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Google Play build: no updater in the code, so no GitHub request in the disclosure. */
class DisclosureNetworkTest {
    private val access = Disclosure.NOTIFICATION_ACCESS.paragraphs.joinToString(" ") { AppStrings.text(it) }

    @Test
    fun thePlayBuildHasNoUpdaterCode() {
        for (name in listOf("UpdateChecker", "GithubReleaseFetcher", "UpdateViewModel")) {
            assertThrows(ClassNotFoundException::class.java) { Class.forName("com.priyanshu.tideline.update.$name") }
        }
    }

    @Test
    fun soItsDisclosureDoesNotMentionAnUpdateCheck() {
        assertFalse(access.contains("GitHub"))
        assertFalse(access.contains("newer version"))
        assertTrue(access.contains("Tideline makes no other network requests"))
    }
}
