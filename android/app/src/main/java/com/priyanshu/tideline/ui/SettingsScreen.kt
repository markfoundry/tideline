package com.priyanshu.tideline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanshu.tideline.WidgetStyle
import com.priyanshu.tideline.update.CheckUi
import com.priyanshu.tideline.update.DownloadUi
import com.priyanshu.tideline.update.UpdateStatus

/** What the update rows and banner show. */
class UpdateUiState(
    val versionName: String,
    val autoCheck: Boolean,
    val check: CheckUi,
    val available: UpdateStatus.Available?,
    val download: DownloadUi,
)

class SettingsState(
    val accessGranted: Boolean,
    val anyPlayer: Boolean,
    val lyrics: Boolean,
    /** The floating line is switched on and Android lets us draw it. */
    val floating: Boolean,
    val style: WidgetStyle,
    /** Android 13+ blocks notification access for sideloaded apps until "Allow restricted settings" is ticked. */
    val showRestrictedHelp: Boolean,
    val canPinWidget: Boolean,
    val updates: UpdateUiState,
)

class SettingsActions(
    val onOpenAccess: () -> Unit,
    val onOpenAppInfo: () -> Unit,
    val onOpenBattery: () -> Unit,
    val onAnyPlayer: (Boolean) -> Unit,
    val onLyrics: (Boolean) -> Unit,
    val onFloating: (Boolean) -> Unit,
    val onStyle: (WidgetStyle) -> Unit,
    val onAddWidget: () -> Unit,
    val onOpenLyrics: () -> Unit,
    val onAutoCheckUpdates: (Boolean) -> Unit,
    val onCheckUpdates: () -> Unit,
    val onDownloadUpdate: () -> Unit,
    val onInstallUpdate: () -> Unit,
    val onOpenReleasePage: () -> Unit,
)

@Composable
fun SettingsScreen(state: SettingsState, actions: SettingsActions) {
    val dark = isSystemInDarkTheme()
    Column(
        Modifier.fillMaxSize().background(Glass.base(dark)).systemBarsPadding()
            .verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Tideline", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Spotify on your home screen, with synced lyrics.",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), fontSize = 15.sp,
        )

        state.updates.available?.let { UpdateBanner(it, state.updates.download, actions) }

        Section(
            title = "Notification access",
            badge = if (state.accessGranted) "On" else "Off",
            body = "Android only shows what is playing to apps with notification access. Tideline uses it for media " +
                "sessions only: it does not read, store or send your notifications.",
        ) {
            if (!state.accessGranted && state.showRestrictedHelp) {
                Text(
                    "If the switch is greyed out: open App info, tap the three dots at the top right, choose " +
                        "Allow restricted settings, then come back here.",
                    fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
                OutlinedButton(onClick = actions.onOpenAppInfo, Modifier.fillMaxWidth()) { Text("Open App info") }
            }
            if (state.accessGranted) {
                OutlinedButton(onClick = actions.onOpenAccess, Modifier.fillMaxWidth()) { Text("Open access settings") }
            } else {
                Button(onClick = actions.onOpenAccess, Modifier.fillMaxWidth()) { Text("Grant access") }
            }
        }

        Section(
            title = "Player",
            body = "Spotify only by default. Turn this on to also follow YouTube Music, a browser or any other app " +
                "that shows media controls.",
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Any player", Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Switch(checked = state.anyPlayer, onCheckedChange = actions.onAnyPlayer)
            }
        }

        Section(
            title = "Lyrics",
            body = "Synced lyrics from LRCLIB in the widget and on the lyrics screen. Off: nothing is fetched and the " +
                "cover art fills the widget instead.",
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Show lyrics", Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Switch(checked = state.lyrics, onCheckedChange = actions.onLyrics)
            }
        }

        Section(
            title = "Floating lyrics",
            body = "One lyric line that floats over other apps while a song plays. Drag it anywhere, tap the cross to " +
                "close it. Android asks you to allow \"Display over other apps\" the first time.",
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Show over other apps", Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Switch(checked = state.floating && state.lyrics, onCheckedChange = actions.onFloating, enabled = state.lyrics)
            }
            if (!state.lyrics) {
                Text("Turn on Show lyrics first.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            }
        }

        Section(
            title = "Widget style",
            body = "Art: the cover fills the widget. Clean: a plain card that follows light and dark mode.",
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(WidgetStyle.ART to "Art", WidgetStyle.CLEAN to "Clean").forEach { (value, label) ->
                    if (state.style == value) {
                        Button(onClick = { actions.onStyle(value) }, Modifier.weight(1f)) { Text(label) }
                    } else {
                        OutlinedButton(onClick = { actions.onStyle(value) }, Modifier.weight(1f)) { Text(label) }
                    }
                }
            }
        }

        Section(
            title = "Keep it running",
            body = "Samsung and some other brands stop background apps, which freezes the widget. Set Tideline to " +
                "Unrestricted: Settings, Apps, Tideline, Battery.",
        ) {
            OutlinedButton(onClick = actions.onOpenBattery, Modifier.fillMaxWidth()) { Text("Battery settings") }
        }

        Section(
            title = "Widget",
            body = if (state.canPinWidget) "Add the widget to your home screen. Tapping it opens Spotify."
            else "Touch and hold the home screen, choose Widgets, then Tideline.",
        ) {
            if (state.canPinWidget) Button(onClick = actions.onAddWidget, Modifier.fillMaxWidth()) { Text("Add widget") }
            OutlinedButton(onClick = actions.onOpenLyrics, Modifier.fillMaxWidth()) { Text("Open lyrics screen") }
        }

        Section(
            title = "Updates",
            body = "Tideline looks for a newer release on GitHub at most once a day when you open it. Nothing is " +
                "installed without your OK.",
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Check for updates automatically", Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Switch(checked = state.updates.autoCheck, onCheckedChange = actions.onAutoCheckUpdates)
            }
            OutlinedButton(
                onClick = actions.onCheckUpdates, Modifier.fillMaxWidth(),
                enabled = state.updates.check != CheckUi.CHECKING,
            ) { Text("Check for updates") }
            checkMessage(state.updates.check)?.let {
                Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            }
        }
        Text(
            "Tideline ${state.updates.versionName}", Modifier.fillMaxWidth(), fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
        )
        Spacer(Modifier.height(8.dp))
    }
}

private fun checkMessage(check: CheckUi): String? = when (check) {
    CheckUi.CHECKING -> "Checking..."
    CheckUi.UP_TO_DATE -> "You're up to date."
    CheckUi.FAILED -> "Couldn't check for updates. Try again later."
    CheckUi.IDLE -> null
}

@Composable
private fun UpdateBanner(update: UpdateStatus.Available, download: DownloadUi, actions: SettingsActions) {
    val onBanner = MaterialTheme.colorScheme.onPrimary
    val busy = download is DownloadUi.Preparing || download is DownloadUi.Downloading || download is DownloadUi.Verifying
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = onBanner),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Update available: v${update.version}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(updateMessage(download), fontSize = 14.sp)
            if (download is DownloadUi.Downloading && download.percent >= 0) {
                LinearProgressIndicator(progress = { download.percent / 100f }, Modifier.fillMaxWidth(), color = onBanner)
            } else if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = onBanner)
            }
            val colors = ButtonDefaults.buttonColors(containerColor = onBanner, contentColor = MaterialTheme.colorScheme.primary)
            if (download is DownloadUi.Ready) {
                Button(onClick = actions.onInstallUpdate, Modifier.fillMaxWidth(), colors = colors) { Text("Install") }
            } else {
                Button(onClick = actions.onDownloadUpdate, Modifier.fillMaxWidth(), enabled = !busy, colors = colors) { Text("Download") }
            }
            OutlinedButton(onClick = actions.onOpenReleasePage, Modifier.fillMaxWidth()) {
                Text("Release page", color = onBanner)
            }
        }
    }
}

private fun updateMessage(download: DownloadUi): String = when (download) {
    DownloadUi.None -> "A newer Tideline is ready. Download it and Android asks before it installs."
    DownloadUi.Preparing -> "Getting ready..."
    is DownloadUi.Downloading -> if (download.percent >= 0) "Downloading ${download.percent}%" else "Downloading..."
    DownloadUi.Verifying -> "Checking the download..."
    is DownloadUi.Ready ->
        if (download.needsInstallPermission) "Allow Tideline to install apps in the screen that opened, then come back and tap Install."
        else "Downloaded. Tap Install to continue."
    is DownloadUi.Failed -> download.message
}

@Composable
private fun Section(title: String, body: String, badge: String? = null, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                badge?.let {
                    Text(
                        it, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        color = if (it == "On") androidx.compose.ui.graphics.Color(0xFF1B8F4A) else MaterialTheme.colorScheme.error,
                    )
                }
            }
            Text(body, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f))
            content()
        }
    }
}
