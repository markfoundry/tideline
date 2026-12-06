package com.priyanshu.tideline.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.priyanshu.tideline.R
import com.priyanshu.tideline.update.CheckUi
import com.priyanshu.tideline.update.DownloadUi

/** Text for the screen: a string resource with its arguments, or words that are already final. */
sealed interface UiText {
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
    data class Plain(val text: String) : UiText
}

@Composable
fun UiText.resolve(): String = when (this) {
    is UiText.Res -> stringResource(id, *args.toTypedArray())
    is UiText.Plain -> text
}

@StringRes
fun checkMessage(check: CheckUi): Int? = when (check) {
    CheckUi.CHECKING -> R.string.check_checking
    CheckUi.UP_TO_DATE -> R.string.check_up_to_date
    CheckUi.FAILED -> R.string.check_failed
    CheckUi.IDLE -> null
}

/** How the update banner looks for one download state. */
data class BannerUi(
    val message: UiText,
    /** Download is disabled while busy. */
    val busy: Boolean,
    /** 0..1 for a known percent, null for an indeterminate bar. Only read while [busy]. */
    val progress: Float?,
    /** Install instead of Download once the APK is verified. */
    val install: Boolean,
)

private fun res(@StringRes id: Int, vararg args: Any) = UiText.Res(id, args.toList())

fun bannerUi(download: DownloadUi): BannerUi = when (download) {
    DownloadUi.None -> BannerUi(res(R.string.banner_idle), busy = false, progress = null, install = false)
    DownloadUi.Preparing -> BannerUi(res(R.string.banner_preparing), busy = true, progress = null, install = false)
    is DownloadUi.Downloading ->
        if (download.percent >= 0) {
            BannerUi(res(R.string.banner_downloading_percent, download.percent), busy = true, progress = download.percent / 100f, install = false)
        } else {
            BannerUi(res(R.string.banner_downloading), busy = true, progress = null, install = false)
        }
    DownloadUi.Verifying -> BannerUi(res(R.string.banner_verifying), busy = true, progress = null, install = false)
    is DownloadUi.Ready -> BannerUi(
        res(if (download.needsInstallPermission) R.string.banner_ready_needs_permission else R.string.banner_ready),
        busy = false, progress = null, install = true,
    )
    is DownloadUi.Failed -> BannerUi(UiText.Plain(download.message), busy = false, progress = null, install = false)
}
