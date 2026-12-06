package com.priyanshu.tideline.ui

import com.priyanshu.tideline.update.CheckUi
import com.priyanshu.tideline.update.DownloadUi

fun checkMessage(check: CheckUi): String? = when (check) {
    CheckUi.CHECKING -> "Checking..."
    CheckUi.UP_TO_DATE -> "You're up to date."
    CheckUi.FAILED -> "Couldn't check for updates. Try again later."
    CheckUi.IDLE -> null
}

/** How the update banner looks for one download state. */
data class BannerUi(
    val message: String,
    /** Download is disabled while busy. */
    val busy: Boolean,
    /** 0..1 for a known percent, null for an indeterminate bar. Only read while [busy]. */
    val progress: Float?,
    /** Install instead of Download once the APK is verified. */
    val install: Boolean,
)

fun bannerUi(download: DownloadUi): BannerUi = when (download) {
    DownloadUi.None -> BannerUi("A newer Tideline is ready. Download it and Android asks before it installs.", busy = false, progress = null, install = false)
    DownloadUi.Preparing -> BannerUi("Getting ready...", busy = true, progress = null, install = false)
    is DownloadUi.Downloading ->
        if (download.percent >= 0) BannerUi("Downloading ${download.percent}%", busy = true, progress = download.percent / 100f, install = false)
        else BannerUi("Downloading...", busy = true, progress = null, install = false)
    DownloadUi.Verifying -> BannerUi("Checking the download...", busy = true, progress = null, install = false)
    is DownloadUi.Ready -> BannerUi(
        if (download.needsInstallPermission) "Allow Tideline to install apps in the screen that opened, then come back and tap Install."
        else "Downloaded. Tap Install to continue.",
        busy = false, progress = null, install = true,
    )
    is DownloadUi.Failed -> BannerUi(download.message, busy = false, progress = null, install = false)
}
