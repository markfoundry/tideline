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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanshu.tideline.R
import com.priyanshu.tideline.WidgetStyle

class SettingsState(
    val accessGranted: Boolean,
    val anyPlayer: Boolean,
    val lyrics: Boolean,
    /** Show lyrics is on but the disclosure was not accepted, so nothing is looked up yet. */
    val lyricsWaiting: Boolean = false,
    /** The floating line is switched on and Android lets us draw it. */
    val floating: Boolean,
    val style: WidgetStyle,
    /** Android 13+ blocks notification access for sideloaded apps until "Allow restricted settings" is ticked. */
    val showRestrictedHelp: Boolean,
    val canPinWidget: Boolean,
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
    val onPlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onOpenSpotify: () -> Unit,
)

/** Home: the flavour's banner, what is playing, setup still to do, then the settings groups and the flavour's last group. */
@Composable
fun SettingsScreen(state: SettingsState, actions: SettingsActions, flavor: HomeFlavor, scroll: ScrollState = rememberScrollState()) {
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
            flavor.Banner(dark)
            NowPlayingCard(heroMode(state.accessGranted, state.hero.track, state.anyPlayer), state.hero, state.canOpenSpotify, actions)
            SetupChecklist(state, actions, dark)
            LyricsGroup(state, actions, dark)
            WidgetGroup(state, actions, dark)
            PlayerGroup(state, actions, dark)
            flavor.LastGroup(dark)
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
            stringResource(R.string.app_name), Modifier.semantics { heading() },
            color = Glass.fg(dark), fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun LyricsGroup(state: SettingsState, actions: SettingsActions, dark: Boolean) = SettingsGroup(stringResource(R.string.group_lyrics), dark) {
    SwitchRow(
        stringResource(R.string.show_lyrics),
        stringResource(
            if (state.lyricsWaiting) R.string.show_lyrics_waiting else if (state.lyrics) R.string.show_lyrics_on else R.string.show_lyrics_off,
        ),
        state.lyrics, actions.onLyrics, dark,
    )
    RowDivider(dark)
    SwitchRow(
        stringResource(R.string.show_over_apps),
        stringResource(if (state.lyrics) R.string.show_over_apps_on else R.string.show_over_apps_needs_lyrics),
        checked = state.floating && state.lyrics, onChange = actions.onFloating, dark = dark, enabled = state.lyrics,
    )
}

@Composable
private fun WidgetGroup(state: SettingsState, actions: SettingsActions, dark: Boolean) = SettingsGroup(stringResource(R.string.group_widget), dark) {
    StyleTiles(state.style, actions.onStyle, dark)
    RowDivider(dark)
    if (state.canPinWidget) {
        ActionRow(
            stringResource(R.string.add_widget),
            stringResource(if (state.widgetAdded) R.string.add_widget_another else R.string.add_widget_first),
            dark, actions.onAddWidget,
        )
    } else {
        ActionRow(stringResource(R.string.add_widget), stringResource(R.string.how_to_add_widget), dark, onClick = null, trailing = null)
    }
    RowDivider(dark)
    ActionRow(stringResource(R.string.open_lyrics_screen), stringResource(R.string.open_lyrics_screen_summary), dark, actions.onOpenLyrics)
}

@Composable
private fun PlayerGroup(state: SettingsState, actions: SettingsActions, dark: Boolean) = SettingsGroup(stringResource(R.string.group_player), dark) {
    SwitchRow(
        stringResource(R.string.any_player),
        stringResource(if (state.anyPlayer) R.string.any_player_on else R.string.any_player_off),
        state.anyPlayer, actions.onAnyPlayer, dark,
    )
    RowDivider(dark)
    ActionRow(
        stringResource(R.string.notification_access),
        stringResource(if (state.accessGranted) R.string.notification_access_on else R.string.notification_access_off),
        dark, actions.onOpenAccess,
    )
    RowDivider(dark)
    ActionRow(
        stringResource(R.string.keep_running),
        stringResource(if (state.batteryUnrestricted) R.string.keep_running_on else R.string.keep_running_off),
        dark, actions.onOpenBattery,
    )
}
