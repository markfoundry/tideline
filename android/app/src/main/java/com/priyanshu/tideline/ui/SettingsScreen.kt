package com.priyanshu.tideline.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanshu.tideline.R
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
    val hero: HeroState,
    /** Spotify is installed, so the idle card can offer to open it. */
    val canOpenSpotify: Boolean,
    /** At least one Tideline widget is on the home screen. */
    val widgetAdded: Boolean,
    /** Battery is set to Unrestricted, so Samsung's battery manager leaves the widget alone. */
    val batteryUnrestricted: Boolean = false,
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
    val onPlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onOpenSpotify: () -> Unit,
)

/** Home: the update banner, what is playing, setup still to do, then four groups of settings. */
@Composable
fun SettingsScreen(state: SettingsState, actions: SettingsActions, scroll: ScrollState = rememberScrollState()) {
    val dark = isSystemInDarkTheme()
    Box(Modifier.fillMaxSize().background(Glass.base(dark))) {
        DuskGlow(dark)
        Column(
            Modifier.fillMaxSize().statusBarsPadding()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .verticalScroll(scroll).navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Header(dark)
            state.updates.available?.let { UpdateBanner(it, state.updates.download, actions, dark) }
            NowPlayingCard(heroMode(state.accessGranted, state.hero.track, state.anyPlayer), state.hero, state.canOpenSpotify, actions)
            SetupChecklist(state, actions, dark)
            LyricsGroup(state, actions, dark)
            WidgetGroup(state, actions, dark)
            PlayerGroup(state, actions, dark)
            UpdatesGroup(state.updates, actions, dark)
        }
    }
}

/** A soft wash of the dusk gradient behind the top of the screen. */
@Composable
private fun DuskGlow(dark: Boolean) {
    val (coral, magenta, indigo) = Glass.dusk
    val first = if (dark) magenta.copy(alpha = 0.30f) else coral.copy(alpha = 0.26f)
    val second = if (dark) indigo.copy(alpha = 0.55f) else magenta.copy(alpha = 0.16f)
    Canvas(Modifier.fillMaxWidth().height(460.dp)) {
        drawRect(Brush.radialGradient(listOf(first, Color.Transparent), center = Offset(size.width * 0.05f, 0f), radius = size.width * 1.05f))
        drawRect(Brush.radialGradient(listOf(second, Color.Transparent), center = Offset(size.width, size.height * 0.15f), radius = size.width * 0.9f))
    }
}

@Composable
private fun Header(dark: Boolean) {
    Row(Modifier.padding(top = 8.dp, start = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Glass.duskBrush), contentAlignment = Alignment.Center) {
            Glyph(R.drawable.ic_wave, Color.White, 22.dp)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            "Tideline", Modifier.semantics { heading() },
            color = Glass.fg(dark), fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun LyricsGroup(state: SettingsState, actions: SettingsActions, dark: Boolean) = SettingsGroup("Lyrics", dark) {
    SwitchRow(
        "Show lyrics",
        if (state.lyrics) "Synced lyrics from LRCLIB." else "Off: the cover fills the widget.",
        state.lyrics, actions.onLyrics, dark,
    )
    RowDivider(dark)
    SwitchRow(
        "Show over other apps",
        if (state.lyrics) "One lyric line, floating over any app." else "Turn on Show lyrics first.",
        checked = state.floating && state.lyrics, onChange = actions.onFloating, dark = dark, enabled = state.lyrics,
    )
}

@Composable
private fun WidgetGroup(state: SettingsState, actions: SettingsActions, dark: Boolean) = SettingsGroup("Widget", dark) {
    StyleTiles(state.style, actions.onStyle, dark)
    RowDivider(dark)
    if (state.canPinWidget) {
        ActionRow("Add widget", if (state.widgetAdded) "Add another to your home screen." else "Put it on your home screen.", dark, actions.onAddWidget)
    } else {
        ActionRow("Add widget", HOW_TO_ADD_WIDGET, dark, onClick = null, trailing = null)
    }
    RowDivider(dark)
    ActionRow("Open lyrics screen", "Full screen synced lyrics and controls.", dark, actions.onOpenLyrics)
}

@Composable
private fun PlayerGroup(state: SettingsState, actions: SettingsActions, dark: Boolean) = SettingsGroup("Player", dark) {
    SwitchRow(
        "Any player",
        if (state.anyPlayer) "Follows any app with media controls." else "Spotify only. Turn on to follow any app.",
        state.anyPlayer, actions.onAnyPlayer, dark,
    )
    RowDivider(dark)
    ActionRow(
        "Notification access",
        if (state.accessGranted) "On. Used only to see what's playing." else "Off. Tideline can't see your player.",
        dark, actions.onOpenAccess,
    )
    RowDivider(dark)
    ActionRow(
        "Keep it running",
        if (state.batteryUnrestricted) "On. Battery is set to Unrestricted." else "Widget freezing? Set battery to Unrestricted.",
        dark, actions.onOpenBattery,
    )
}

@Composable
private fun UpdatesGroup(updates: UpdateUiState, actions: SettingsActions, dark: Boolean) = SettingsGroup("Updates", dark) {
    SwitchRow("Check automatically", "Once a day. You approve every install.", updates.autoCheck, actions.onAutoCheckUpdates, dark)
    RowDivider(dark)
    val checking = updates.check == CheckUi.CHECKING
    ActionRow(
        "Check for updates", checkMessage(updates.check) ?: "Look for a newer release on GitHub.", dark,
        actions.onCheckUpdates, enabled = !checking,
        trailing = {
            if (checking) CircularProgressIndicator(Modifier.size(20.dp), color = Glass.accent(dark), strokeWidth = 2.dp)
            else Chevron(dark)
        },
    )
    RowDivider(dark)
    ActionRow("Version", null, dark, onClick = null, trailing = {
        Text(updates.versionName, color = Glass.fg2(dark), fontSize = 15.sp)
    })
}
