package com.priyanshu.tideline.ui

import com.priyanshu.tideline.core.LyricLine
import com.priyanshu.tideline.core.LyricTimeline
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.update.CheckUi
import com.priyanshu.tideline.update.DownloadUi

/** The two things a new install has to do before the widget can work. */
enum class SetupStep { NOTIFICATION_ACCESS, ADD_WIDGET }

/** Steps still to do, in order. Empty means setup is finished and the checklist hides. */
fun pendingSetupSteps(accessGranted: Boolean, widgetAdded: Boolean): List<SetupStep> = buildList {
    if (!accessGranted) add(SetupStep.NOTIFICATION_ACCESS)
    if (!widgetAdded) add(SetupStep.ADD_WIDGET)
}

/** What the now-playing card shows. */
sealed interface HeroMode {
    /** No notification access: the card becomes the setup prompt. */
    data object NeedsAccess : HeroMode

    data class Idle(val anyPlayer: Boolean) : HeroMode

    /** [source] is the player's name, shown only when any player can be followed. */
    data class Playing(val track: NowPlaying, val source: String?) : HeroMode
}

/** Access comes first: a track stored before access was revoked is stale and never shown. */
fun heroMode(accessGranted: Boolean, track: NowPlaying?, anyPlayer: Boolean): HeroMode = when {
    !accessGranted -> HeroMode.NeedsAccess
    track == null -> HeroMode.Idle(anyPlayer)
    else -> HeroMode.Playing(track, track.source.takeIf { anyPlayer && it.isNotBlank() })
}

/** The line being sung, like the widget: nothing before the first line, a note for an instrumental gap. */
fun heroLyric(track: NowPlaying?, lines: List<LyricLine>, nowMs: Long, lyricsOn: Boolean): String? {
    if (!lyricsOn || track == null || lines.isEmpty()) return null
    val index = LyricTimeline.indexAt(track, lines, nowMs) ?: return null
    return lines[index].text.ifEmpty { "♪" }
}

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
