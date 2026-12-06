package com.priyanshu.tideline.ui

import com.priyanshu.tideline.R
import com.priyanshu.tideline.update.CheckUi
import com.priyanshu.tideline.update.DownloadUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The update banner and "Check for updates" row of the direct flavour. */
class UpdateModelsTest {
    private fun res(id: Int, vararg args: Any) = UiText.Res(id, args.toList())

    @Test
    fun everyCheckStateHasItsMessage() {
        assertNull(checkMessage(CheckUi.IDLE))
        assertEquals(R.string.check_checking, checkMessage(CheckUi.CHECKING))
        assertEquals(R.string.check_up_to_date, checkMessage(CheckUi.UP_TO_DATE))
        assertEquals(R.string.check_failed, checkMessage(CheckUi.FAILED))
    }

    @Test
    fun bannerOffersDownloadUntilTheApkIsVerified() {
        val idle = bannerUi(DownloadUi.None)
        assertFalse(idle.busy)
        assertFalse(idle.install)
        assertEquals(res(R.string.banner_idle), idle.message)

        for (busy in listOf(DownloadUi.Preparing, DownloadUi.Downloading(-1), DownloadUi.Downloading(40), DownloadUi.Verifying)) {
            val ui = bannerUi(busy)
            assertTrue("$busy is busy", ui.busy)
            assertFalse("$busy offers no install", ui.install)
        }
    }

    @Test
    fun busyMessagesAndProgress() {
        assertEquals(BannerUi(res(R.string.banner_preparing), busy = true, progress = null, install = false), bannerUi(DownloadUi.Preparing))
        assertEquals(BannerUi(res(R.string.banner_downloading), busy = true, progress = null, install = false), bannerUi(DownloadUi.Downloading(-1)))
        assertEquals(
            BannerUi(res(R.string.banner_downloading_percent, 0), busy = true, progress = 0f, install = false),
            bannerUi(DownloadUi.Downloading(0)),
        )
        assertEquals(
            BannerUi(res(R.string.banner_downloading_percent, 42), busy = true, progress = 0.42f, install = false),
            bannerUi(DownloadUi.Downloading(42)),
        )
        assertEquals(BannerUi(res(R.string.banner_verifying), busy = true, progress = null, install = false), bannerUi(DownloadUi.Verifying))
    }

    @Test
    fun readyOffersInstallAndExplainsThePermission() {
        val ready = bannerUi(DownloadUi.Ready(needsInstallPermission = false))
        assertTrue(ready.install)
        assertFalse(ready.busy)
        assertEquals(res(R.string.banner_ready), ready.message)

        val permission = bannerUi(DownloadUi.Ready(needsInstallPermission = true))
        assertTrue(permission.install)
        assertEquals(res(R.string.banner_ready_needs_permission), permission.message)
    }

    @Test
    fun failureShowsItsOwnMessageAndAllowsARetry() {
        val failed = bannerUi(DownloadUi.Failed("The download did not finish."))
        assertEquals(UiText.Plain("The download did not finish."), failed.message)
        assertFalse(failed.busy)
        assertFalse(failed.install)
    }
}
