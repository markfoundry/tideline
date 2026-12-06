package com.priyanshu.tideline.debug

import androidx.compose.runtime.Composable
import com.priyanshu.tideline.ui.HomeFlavor
import com.priyanshu.tideline.ui.UpdateActions
import com.priyanshu.tideline.ui.UpdateBanner
import com.priyanshu.tideline.ui.UpdatesGroup
import com.priyanshu.tideline.update.CheckUi
import com.priyanshu.tideline.update.DownloadUi
import com.priyanshu.tideline.update.UpdateStatus

/** The update banner and Updates group in the state a HomePreviewActivity scenario names. */
internal fun previewHomeFlavor(scenario: String): HomeFlavor {
    val update = UpdateStatus.Available("0.2.0", "https://example.invalid/notes", "https://example.invalid/app.apk", "tideline-0.2.0.apk", null)
    val download = when (scenario) {
        "preparing" -> DownloadUi.Preparing
        "downloading" -> DownloadUi.Downloading(42)
        "downloading-unknown" -> DownloadUi.Downloading(-1)
        "verifying" -> DownloadUi.Verifying
        "ready" -> DownloadUi.Ready(needsInstallPermission = false)
        "ready-needs-permission" -> DownloadUi.Ready(needsInstallPermission = true)
        "failed" -> DownloadUi.Failed("The download did not finish. The release page is open in your browser.")
        else -> DownloadUi.None
    }
    val updateScenarios = setOf("update-available", "preparing", "downloading", "downloading-unknown", "verifying", "ready", "ready-needs-permission", "failed")
    val check = when (scenario) {
        "check-checking" -> CheckUi.CHECKING
        "check-up-to-date" -> CheckUi.UP_TO_DATE
        "check-failed" -> CheckUi.FAILED
        else -> CheckUi.IDLE
    }
    val available = update.takeIf { scenario in updateScenarios }
    val actions = UpdateActions(onAutoCheck = {}, onCheck = {}, onDownload = {}, onInstall = {}, onOpenReleasePage = {})
    return object : HomeFlavor {
        @Composable
        override fun Banner(dark: Boolean) {
            available?.let { UpdateBanner(it, download, actions, dark) }
        }

        @Composable
        override fun LastGroup(dark: Boolean) = UpdatesGroup("0.1.0", autoCheck = true, check = check, actions = actions, dark = dark)
    }
}
