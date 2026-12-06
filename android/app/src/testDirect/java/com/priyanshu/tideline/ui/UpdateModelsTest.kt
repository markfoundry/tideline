package com.priyanshu.tideline.ui

import com.priyanshu.tideline.update.CheckUi
import com.priyanshu.tideline.update.DownloadUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The update banner and "Check for updates" row of the direct flavour. */
class UpdateModelsTest {
    @Test
    fun everyCheckStateHasItsMessage() {
        assertNull(checkMessage(CheckUi.IDLE))
        assertEquals("Checking...", checkMessage(CheckUi.CHECKING))
        assertEquals("You're up to date.", checkMessage(CheckUi.UP_TO_DATE))
        assertEquals("Couldn't check for updates. Try again later.", checkMessage(CheckUi.FAILED))
    }

    @Test
    fun bannerOffersDownloadUntilTheApkIsVerified() {
        val idle = bannerUi(DownloadUi.None)
        assertFalse(idle.busy)
        assertFalse(idle.install)
        assertTrue(idle.message.startsWith("A newer Tideline is ready"))

        for (busy in listOf(DownloadUi.Preparing, DownloadUi.Downloading(-1), DownloadUi.Downloading(40), DownloadUi.Verifying)) {
            val ui = bannerUi(busy)
            assertTrue("$busy is busy", ui.busy)
            assertFalse("$busy offers no install", ui.install)
        }
    }

    @Test
    fun busyMessagesAndProgress() {
        assertEquals(BannerUi("Getting ready...", busy = true, progress = null, install = false), bannerUi(DownloadUi.Preparing))
        assertEquals(BannerUi("Downloading...", busy = true, progress = null, install = false), bannerUi(DownloadUi.Downloading(-1)))
        assertEquals(BannerUi("Downloading 0%", busy = true, progress = 0f, install = false), bannerUi(DownloadUi.Downloading(0)))
        assertEquals(BannerUi("Downloading 42%", busy = true, progress = 0.42f, install = false), bannerUi(DownloadUi.Downloading(42)))
        assertEquals(BannerUi("Checking the download...", busy = true, progress = null, install = false), bannerUi(DownloadUi.Verifying))
    }

    @Test
    fun readyOffersInstallAndExplainsThePermission() {
        val ready = bannerUi(DownloadUi.Ready(needsInstallPermission = false))
        assertTrue(ready.install)
        assertFalse(ready.busy)
        assertEquals("Downloaded. Tap Install to continue.", ready.message)

        val permission = bannerUi(DownloadUi.Ready(needsInstallPermission = true))
        assertTrue(permission.install)
        assertTrue(permission.message.startsWith("Allow Tideline to install apps"))
    }

    @Test
    fun failureShowsItsOwnMessageAndAllowsARetry() {
        val failed = bannerUi(DownloadUi.Failed("The download did not finish."))
        assertEquals("The download did not finish.", failed.message)
        assertFalse(failed.busy)
        assertFalse(failed.install)
    }
}
