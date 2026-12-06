package com.priyanshu.tideline.ui

import com.priyanshu.tideline.AppStrings
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The GitHub (direct) build checks GitHub for updates, by default, so its disclosure has to say so. */
class DisclosureNetworkTest {
    private val access = Disclosure.NOTIFICATION_ACCESS.paragraphs.joinToString(" ") { AppStrings.text(it) }

    @Test
    fun theDirectBuildHasTheUpdater() {
        assertNotNull(Class.forName("com.priyanshu.tideline.update.UpdateChecker"))
        assertNotNull(Class.forName("com.priyanshu.tideline.update.GithubReleaseFetcher"))
    }

    @Test
    fun soItsDisclosureNamesTheGitHubUpdateCheckAndHowToTurnItOff() {
        assertTrue(access.contains("asks GitHub whether a newer version exists"))
        // UpdateChecker.checkIfDue: once a day at most, and only with the switch on. UpdateViewModel.checkNow: on request.
        assertTrue(access.contains("at most once a day"))
        assertTrue(access.contains("you can turn that off in the settings"))
        assertTrue(access.contains("Check for updates"))
        assertTrue(access.contains("downloads an update only when you ask"))
        assertTrue(access.contains("makes no other network requests"))
    }
}
