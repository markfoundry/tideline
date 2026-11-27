package com.priyanshu.tideline.widget

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.LocalAppWidgetOptions
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.priyanshu.tideline.MainActivity
import com.priyanshu.tideline.R
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.PlaybackState
import com.priyanshu.tideline.ui.Glass
import com.priyanshu.tideline.media.ControllerPicker
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private enum class Layout { SMALL, MEDIUM, LARGE }

/** Tapping the widget opens the player it shows (Spotify unless "any player" picked another), else Tideline. */
private fun playerIntent(context: Context, track: NowPlaying?): Intent {
    val packages = context.packageManager
    val player = track?.sourcePackage.orEmpty().ifEmpty { ControllerPicker.SPOTIFY }
    return packages.getLaunchIntentForPackage(player)
        ?: packages.getLaunchIntentForPackage(ControllerPicker.SPOTIFY)
        ?: Intent(context, MainActivity::class.java)
}

/**
 * Samsung's launcher reports a widget bigger than it shows it (`hsResizeRatio`, 0.83 on a Galaxy S24) and
 * the user's font size shrinks sp text on top of that. Both are undone here so every size below is the size
 * the user actually sees.
 */
private class UiScale(val k: Float, val fontScale: Float, val dark: Boolean)

private val LocalScale = staticCompositionLocalOf { UiScale(1f, 1f, false) }

@Composable
private fun dp(visibleDp: Float): Dp = (visibleDp * LocalScale.current.k).dp

@Composable
private fun sp(visibleSp: Float): TextUnit = (visibleSp * LocalScale.current.k / LocalScale.current.fontScale).sp

private const val HS_RESIZE_RATIO = "hsResizeRatio"

private fun clock(ms: Long): String {
    val total = max(ms, 0) / 1000
    return "%d:%02d".format(total / 60, total % 60)
}

// Glance has no LocalConfiguration, so the font scale and night mode are read from the context.
@SuppressLint("LocalContextConfigurationRead")
@Composable
fun TidelineContent(data: WidgetData) {
    val context = LocalContext.current
    val ratio = LocalAppWidgetOptions.current.getFloat(HS_RESIZE_RATIO, 1f).takeIf { it in 0.5f..1f } ?: 1f
    val fontScale = context.resources.configuration.fontScale.coerceIn(0.5f, 1f)
    val dark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val width = LocalSize.current.width * ratio
    val height = LocalSize.current.height * ratio
    val layout = when {
        width < 200.dp -> Layout.SMALL
        height >= 150.dp -> Layout.LARGE
        else -> Layout.MEDIUM
    }
    val track = data.track
    // No lyrics: let the cover art fill the widget instead of leaving an empty lyrics area. The small
    // layout is always cover style, because there is no room for lyrics in it anyway.
    val cover = track != null && (layout == Layout.SMALL || (!data.hasSyncedLyrics && layout != Layout.SMALL))

    CompositionLocalProvider(LocalScale provides UiScale(1f / ratio, fontScale, dark)) {
        Box(
            modifier = GlanceModifier.fillMaxSize().appWidgetBackground()
                .cornerRadius(android.R.dimen.system_app_widget_background_radius)
                .clickable(actionStartActivity(remember(track?.sourcePackage) { playerIntent(context, track) })),
        ) {
            if (cover) CoverBackdrop(data.art) else GlassBackdrop(data.backdrop)
            when {
                track == null -> NothingPlaying()
                layout == Layout.SMALL -> SmallLayout(track, data, width.value)
                cover && layout == Layout.LARGE -> CoverLarge(track, data, roomy = height >= 240.dp)
                cover -> CoverMedium(track, data.lyricsEnabled)
                layout == Layout.LARGE -> LargeLayout(track, data, roomy = height >= 240.dp)
                else -> MediumLayout(track, data, height.value)
            }
        }
    }
}

// region backdrops

@Composable
private fun GlassBackdrop(backdrop: Bitmap?) {
    val image = backdrop?.let { ImageProvider(it) } ?: ImageProvider(R.drawable.art_placeholder)
    Image(image, null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
    Box(GlanceModifier.fillMaxSize().background(GlassColors.veil)) {}
}

@Composable
private fun CoverBackdrop(art: Bitmap?) {
    val image = art?.let { ImageProvider(it) } ?: ImageProvider(R.drawable.art_placeholder)
    Image(image, null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
    Image(ImageProvider(R.drawable.scrim_cover), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
}

// endregion

// region pieces

@Composable
private fun text(color: ColorProvider, size: Float, weight: FontWeight = FontWeight.Normal) =
    TextStyle(color = color, fontSize = sp(size), fontWeight = weight)

@Composable
private fun ArtImage(art: Bitmap?, side: Float, radius: Float) {
    val image = art?.let { ImageProvider(it) } ?: ImageProvider(R.drawable.art_placeholder)
    Image(image, null, GlanceModifier.size(dp(side)).cornerRadius(dp(radius)), contentScale = ContentScale.Crop)
}

@Composable
private fun SourceTag(track: NowPlaying, color: ColorProvider) {
    if (track.source.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(GlanceModifier.size(dp(7f)).cornerRadius(dp(3.5f)).background(GlassColors.spotifyGreen)) {}
        Spacer(GlanceModifier.width(dp(4f)))
        Text(track.source, style = text(color, 11f, FontWeight.Medium), maxLines = 1)
    }
}

@Composable
private fun Chip(label: String) {
    Box(GlanceModifier.background(GlassColors.onArtChipBg).cornerRadius(dp(11f)).padding(horizontal = dp(9f), vertical = dp(3f))) {
        Text(label, style = text(GlassColors.onArt, 11f, FontWeight.Medium), maxLines = 1)
    }
}

@Composable
private fun TitleBlock(track: NowPlaying, fg: ColorProvider, fg2: ColorProvider, titleSize: Float = 16f, showAlbum: Boolean = false) {
    Column {
        Text(track.title, style = text(fg, titleSize, FontWeight.Bold), maxLines = 1)
        Text(track.artist, style = text(fg2, 13f), maxLines = 1)
        if (showAlbum) Text(track.album, style = text(fg2, 13f), maxLines = 1)
    }
}

@Composable
private fun Glyph(@DrawableRes icon: Int, tint: ColorProvider, side: Float) {
    Image(ImageProvider(icon), null, GlanceModifier.size(dp(side)), colorFilter = ColorFilter.tint(tint))
}

@Composable
private fun PlayButton(playing: Boolean, diameter: Float, fill: ColorProvider, icon: ColorProvider) {
    Box(
        modifier = GlanceModifier.size(dp(diameter)).cornerRadius(dp(diameter / 2)).background(fill)
            .clickable(actionRunCallback<PlayPauseAction>()),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(if (playing) R.drawable.ic_pause else R.drawable.ic_play, icon, diameter * 0.5f)
    }
}

@Composable
private fun SideButton(@DrawableRes icon: Int, tint: ColorProvider, action: Action, box: Float = 40f) {
    Box(GlanceModifier.size(dp(box)).clickable(action), contentAlignment = Alignment.Center) { Glyph(icon, tint, box * 0.6f) }
}

@Composable
private fun Controls(
    playing: Boolean, fg: ColorProvider, fill: ColorProvider, icon: ColorProvider,
    playSize: Float = 44f, sideBox: Float = 40f,
) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
        SideButton(R.drawable.ic_prev, fg, actionRunCallback<PreviousAction>(), sideBox)
        Spacer(GlanceModifier.width(dp(14f)))
        PlayButton(playing, playSize, fill, icon)
        Spacer(GlanceModifier.width(dp(14f)))
        SideButton(R.drawable.ic_next, fg, actionRunCallback<NextAction>(), sideBox)
    }
}

@Composable
private fun ProgressBar(track: NowPlaying, nowMs: Long, onArt: Boolean, times: Boolean) {
    val dark = LocalScale.current.dark
    val fill = (if (onArt) androidx.compose.ui.graphics.Color.White else Glass.fg(dark)).toArgb()
    val trackColor = (if (onArt) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.3f) else Glass.chip(dark)).toArgb()
    val timeColor = if (onArt) GlassColors.onArt2 else GlassColors.fg2
    Column(GlanceModifier.fillMaxWidth()) {
        Image(
            ImageProvider(progressBitmap(track.fraction(nowMs), fill, trackColor)), null,
            GlanceModifier.fillMaxWidth().height(dp(4f)), contentScale = ContentScale.FillBounds,
        )
        if (times) {
            val position = track.positionAt(nowMs)
            Row(GlanceModifier.fillMaxWidth().padding(top = dp(3f))) {
                Text(clock(position), style = text(timeColor, 11f), maxLines = 1)
                Spacer(GlanceModifier.defaultWeight())
                Text("-" + clock(track.durationMs - position), style = text(timeColor, 11f), maxLines = 1)
            }
        }
    }
}

@Composable
private fun NothingPlaying() {
    Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
        Glyph(R.drawable.ic_note, GlassColors.fg, 28f)
        Spacer(GlanceModifier.height(dp(6f)))
        Text("Nothing playing", style = text(GlassColors.fg, 14f, FontWeight.Medium))
        Text("Open Spotify", style = text(GlassColors.fg2, 12f))
    }
}

// endregion

// region layouts

/** About 2x2. Cover art fills the widget, with the title over it, like a classic album widget. */
@Composable
private fun SmallLayout(track: NowPlaying, data: WidgetData, visibleWidth: Float) {
    Column(GlanceModifier.fillMaxSize().padding(dp(12f))) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (visibleWidth >= 130f) Chip(track.source.ifEmpty { "Now playing" })
            Spacer(GlanceModifier.defaultWeight())
            PlayButton(track.state == PlaybackState.PLAYING, 40f, GlassColors.onArt, GlassColors.onArtDark)
        }
        Spacer(GlanceModifier.defaultWeight())
        Text(track.title, style = text(GlassColors.onArt, 16f, FontWeight.Bold), maxLines = 1)
        Text(track.artist, style = text(GlassColors.onArt2, 13f), maxLines = 1)
        data.lyrics.current?.let {
            Text(it, modifier = GlanceModifier.padding(top = dp(4f)), style = text(GlassColors.onArt, 13f, FontWeight.Medium), maxLines = 2)
        }
    }
}

/** A wide, short widget (about 4x1): art, title, the current line and the controls. */
@Composable
private fun MediumLayout(track: NowPlaying, data: WidgetData, visibleHeight: Float) {
    val short = visibleHeight < 100f
    val inset = if (short) 8f else 10f
    val side = min(visibleHeight - 2 * inset, 96f)
    Row(GlanceModifier.fillMaxSize().padding(dp(inset))) {
        ArtImage(data.art, side, 14f)
        Spacer(GlanceModifier.width(dp(12f)))
        Column(GlanceModifier.defaultWeight().fillMaxSize()) {
            Text(track.title, style = text(GlassColors.fg, 15f, FontWeight.Bold), maxLines = 1)
            Text(
                data.lyrics.current ?: track.artist,
                style = text(if (data.lyrics.current == null) GlassColors.fg2 else GlassColors.fg, 13f, FontWeight.Medium), maxLines = 1,
            )
            Spacer(GlanceModifier.defaultWeight())
            Controls(track.state == PlaybackState.PLAYING, GlassColors.fg, GlassColors.fg, GlassColors.onFg, playSize = 32f, sideBox = 32f)
        }
    }
}

/** About 4x2 and taller. Header, the lyric lines, a slim progress bar and the controls. */
@Composable
private fun LargeLayout(track: NowPlaying, data: WidgetData, roomy: Boolean) {
    Column(GlanceModifier.fillMaxSize().padding(dp(14f))) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            ArtImage(data.art, if (roomy) 56f else 44f, 12f)
            Spacer(GlanceModifier.width(dp(12f)))
            Column(GlanceModifier.defaultWeight()) {
                TitleBlock(track, GlassColors.fg, GlassColors.fg2, showAlbum = roomy)
            }
            SourceTag(track, GlassColors.fg)
        }
        Column(GlanceModifier.defaultWeight().fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val center = data.lyrics.currentIndex ?: -1
            // Compact: the current line and the next two. Roomy: also the line before.
            val rows = data.lyrics.rows.filter { it.id in (if (roomy) center - 1 else center)..(center + 2) }
            rows.forEach { row ->
                val color = if (row.isCurrent) GlassColors.fg else GlassColors.fgFaded(max(0.4f, 0.85f - 0.2f * abs(row.id - center)))
                Text(
                    row.text, modifier = GlanceModifier.padding(vertical = dp(1.5f)),
                    style = text(color, if (row.isCurrent) (if (roomy) 18f else 17f) else (if (roomy) 14f else 13f), if (row.isCurrent) FontWeight.Bold else FontWeight.Medium),
                    maxLines = 1,
                )
            }
        }
        ProgressBar(track, data.nowMs, onArt = false, times = roomy)
        Spacer(GlanceModifier.height(dp(if (roomy) 6f else 4f)))
        Controls(track.state == PlaybackState.PLAYING, GlassColors.fg, GlassColors.fg, GlassColors.onFg, playSize = if (roomy) 44f else 36f, sideBox = if (roomy) 40f else 32f)
    }
}

/** Wide and short, no lyrics: the cover fills it. */
@Composable
private fun CoverMedium(track: NowPlaying, lyricsEnabled: Boolean) {
    Column(GlanceModifier.fillMaxSize().padding(dp(12f))) {
        Row(GlanceModifier.fillMaxWidth()) {
            Chip(track.source.ifEmpty { "Now playing" })
            Spacer(GlanceModifier.defaultWeight())
            if (lyricsEnabled) Chip("No lyrics")
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(GlanceModifier.defaultWeight()) {
                TitleBlock(track, GlassColors.onArt, GlassColors.onArt2, titleSize = 17f)
            }
            Row(
                GlanceModifier.background(GlassColors.onArtPill).cornerRadius(dp(24f)).padding(horizontal = dp(6f), vertical = dp(3f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SideButton(R.drawable.ic_prev, GlassColors.onArt, actionRunCallback<PreviousAction>(), 34f)
                PlayButton(track.state == PlaybackState.PLAYING, 36f, GlassColors.onArt, GlassColors.onArtDark)
                SideButton(R.drawable.ic_next, GlassColors.onArt, actionRunCallback<NextAction>(), 34f)
            }
        }
    }
}

/** About 4x2 and taller, no lyrics: the cover fills it, with title, progress and controls over it. */
@Composable
private fun CoverLarge(track: NowPlaying, data: WidgetData, roomy: Boolean) {
    Column(GlanceModifier.fillMaxSize().padding(dp(14f))) {
        Row(GlanceModifier.fillMaxWidth()) {
            Chip(track.source.ifEmpty { "Now playing" })
            Spacer(GlanceModifier.defaultWeight())
            if (data.lyricsEnabled) Chip("No lyrics")
        }
        Spacer(GlanceModifier.defaultWeight())
        TitleBlock(track, GlassColors.onArt, GlassColors.onArt2, titleSize = 20f, showAlbum = roomy)
        Spacer(GlanceModifier.height(dp(8f)))
        ProgressBar(track, data.nowMs, onArt = true, times = roomy)
        Spacer(GlanceModifier.height(dp(4f)))
        Controls(track.state == PlaybackState.PLAYING, GlassColors.onArt, GlassColors.onArt, GlassColors.onArtDark, playSize = 40f, sideBox = 36f)
    }
}

// endregion
