package com.priyanshu.tideline.widget

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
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
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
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
import com.priyanshu.tideline.WidgetStyle
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.PlaybackState
import com.priyanshu.tideline.media.ControllerPicker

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
 * Samsung's launcher reports a widget bigger than it shows it (`hsResizeRatio`, 0.83 on a Galaxy S24). That is
 * undone here so every dp below is the size the user actually sees. Text follows the user's text size setting,
 * within the limits of [textScale]: [text] is the factor that turns the system's own scaling into that.
 */
internal class UiScale(val k: Float, val text: Float, val dark: Boolean, /** The text size in use, 1 is the default. */ val textScale: Float = 1f)

internal val LocalScale = staticCompositionLocalOf { UiScale(1f, 1f, false) }

@Composable
internal fun dp(visibleDp: Float): Dp = (visibleDp * LocalScale.current.k).dp

@Composable
internal fun sp(visibleSp: Float): TextUnit = (visibleSp * LocalScale.current.k * LocalScale.current.text).sp

/**
 * The only way a widget element becomes tappable: the action and what TalkBack says for it go together, so a
 * button without a label cannot be written. WidgetAccessibilityTest fails on any other use of clickable here.
 */
internal fun GlanceModifier.tap(action: Action, label: String): GlanceModifier =
    clickable(action).semantics { contentDescription = label }

private const val HS_RESIZE_RATIO = "hsResizeRatio"

/** The Clean style: a plain card that follows the system light or dark mode. */
private class CleanPalette(val bg: Color, val fg: Color, val fg2: Color, val track: Color, val fill: Color) {
    val bgP get() = ColorProvider(bg)
    val fgP get() = ColorProvider(fg)
    val fg2P get() = ColorProvider(fg2)

    companion object {
        val Light = CleanPalette(Color(0xFFF6F6F8), Color(0xFF111111), Color(0xFF6B6B70), Color(0xFFDADADD), Color(0xFF8E8E93))
        val Dark = CleanPalette(Color(0xFF141414), Color.White, Color(0xFF8E8E93), Color(0xFF3A3A3C), Color(0xFF8E8E93))
    }
}

/** The Art style keeps the picture: only a pale cover is dimmed, to about half, and the scrim does the rest. */
private const val ART_VEIL_CAP = 0.5f

private val ArtButton = ColorProvider(Color.White.copy(alpha = 0.88f))

// Glance has no LocalConfiguration, so the font scale and night mode are read from the context.
@SuppressLint("LocalContextConfigurationRead")
@Composable
fun TidelineContent(data: WidgetData) {
    val context = LocalContext.current
    val ratio = LocalAppWidgetOptions.current.getFloat(HS_RESIZE_RATIO, 1f).takeIf { it in 0.5f..1f } ?: 1f
    val text = spCorrection(context.resources.configuration.fontScale)
    val dark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val width = LocalSize.current.width * ratio
    val height = LocalSize.current.height * ratio
    val layout = when {
        width < 200.dp -> Layout.SMALL
        height >= 150.dp -> Layout.LARGE
        else -> Layout.MEDIUM
    }
    val track = data.track
    val clean = data.style == WidgetStyle.CLEAN
    val palette = if (dark) CleanPalette.Dark else CleanPalette.Light

    CompositionLocalProvider(LocalScale provides UiScale(1f / ratio, text, dark, textScale(context.resources.configuration.fontScale))) {
        var root = GlanceModifier.fillMaxSize().appWidgetBackground()
        if (clean) root = root.background(palette.bgP)
        Box(
            modifier = root.cornerRadius(android.R.dimen.system_app_widget_background_radius)
                .tap(actionStartActivity(remember(track?.sourcePackage) { playerIntent(context, track) }), data.summary),
        ) {
            when {
                track == null -> {
                    if (!clean) PlaceholderBackdrop()
                    NothingPlaying(if (clean) palette.fgP else GlassColors.fg, if (clean) palette.fg2P else GlassColors.fg2)
                }
                clean -> CleanContent(track, data, layout, width.value, height.value, palette)
                data.style == WidgetStyle.CARD -> CardContent(track, data, width.value, height.value)
                else -> {
                    CoverBackdrop(data.art, R.drawable.scrim_cover, if (isPale(data.brightness)) veilAlpha(data.brightness, cap = ART_VEIL_CAP) else 0f)
                    ArtContent(track, data, layout, height.value)
                }
            }
        }
    }
}

// region backdrops

@Composable
private fun PlaceholderBackdrop() {
    Image(ImageProvider(R.drawable.art_placeholder), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
    Box(GlanceModifier.fillMaxSize().background(GlassColors.veil)) {}
}

/** The cover filling the widget, under a dark veil of [veil] opacity (for pale covers) and a gradient scrim. */
@Composable
internal fun CoverBackdrop(art: Bitmap?, @DrawableRes scrim: Int, veil: Float = 0f, scrimLayers: Int = 1) {
    val image = art?.let { ImageProvider(it) } ?: ImageProvider(R.drawable.art_placeholder)
    Image(image, null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
    if (veil > 0f) Box(GlanceModifier.fillMaxSize().background(ColorProvider(Color.Black.copy(alpha = veil)))) {}
    repeat(scrimLayers) {
        Image(ImageProvider(scrim), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
    }
}

// endregion

// region pieces

@Composable
internal fun text(color: ColorProvider, size: Float, weight: FontWeight = FontWeight.Normal) =
    TextStyle(color = color, fontSize = sp(size), fontWeight = weight)

@Composable
internal fun ArtImage(art: Bitmap?, side: Float, radius: Float) {
    val image = art?.let { ImageProvider(it) } ?: ImageProvider(R.drawable.art_placeholder)
    Image(image, null, GlanceModifier.size(dp(side)).cornerRadius(dp(radius)), contentScale = ContentScale.Crop)
}

@Composable
internal fun Glyph(@DrawableRes icon: Int, tint: ColorProvider, side: Float) {
    Image(ImageProvider(icon), null, GlanceModifier.size(dp(side)), colorFilter = ColorFilter.tint(tint))
}

@Composable
private fun RoundPlayButton(playing: Boolean, diameter: Float) {
    Box(
        modifier = GlanceModifier.size(dp(diameter)).cornerRadius(dp(diameter / 2)).background(ArtButton)
            .tap(actionRunCallback<PlayPauseAction>(), playPauseLabel(playing)),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(if (playing) R.drawable.ic_pause else R.drawable.ic_play, GlassColors.onArtDark, diameter * 0.5f)
    }
}

@Composable
internal fun playPauseLabel(playing: Boolean): String =
    LocalContext.current.getString(if (playing) R.string.a11y_pause else R.string.a11y_play)

/** A plain glyph button with a bigger tap area than the icon. [label] is what TalkBack reads. */
@Composable
internal fun GlyphButton(@DrawableRes icon: Int, @StringRes label: Int, tint: ColorProvider, action: Action, box: Float, glyph: Float) {
    Box(GlanceModifier.size(dp(box)).tap(action, LocalContext.current.getString(label)), contentAlignment = Alignment.Center) {
        Glyph(icon, tint, glyph)
    }
}

@Composable
internal fun PreviousButton(tint: ColorProvider, box: Float, glyph: Float) =
    GlyphButton(R.drawable.ic_prev, R.string.a11y_previous, tint, actionRunCallback<PreviousAction>(), box, glyph)

@Composable
internal fun NextButton(tint: ColorProvider, box: Float, glyph: Float) =
    GlyphButton(R.drawable.ic_next, R.string.a11y_next, tint, actionRunCallback<NextAction>(), box, glyph)

@Composable
private fun PlayPauseGlyphButton(playing: Boolean, tint: ColorProvider, box: Float, glyph: Float) = GlyphButton(
    if (playing) R.drawable.ic_pause else R.drawable.ic_play, if (playing) R.string.a11y_pause else R.string.a11y_play,
    tint, actionRunCallback<PlayPauseAction>(), box, glyph,
)

/**
 * The lyrics bubble in the top right corner: filled while lyrics are on, an outline while they are off. The tap
 * area is 40 dp, the chip inside it is smaller.
 */
@Composable
internal fun LyricsBubble(on: Boolean, overCover: Boolean, needsConsent: Boolean) {
    val chip = if (overCover) GlassColors.onArtPill else if (on) GlassColors.bubbleOn else GlassColors.bubbleOff
    Box(GlanceModifier.fillMaxSize().padding(dp(5f)), contentAlignment = Alignment.TopEnd) {
        val context = LocalContext.current
        // Before the disclosure is accepted the bubble shows "off" and a tap opens the app's prompt: it must not
        // flip the Show lyrics switch behind a state the widget cannot show.
        val label = context.getString(
            if (needsConsent) R.string.a11y_lyrics_set_up else if (on) R.string.a11y_lyrics_turn_off else R.string.a11y_lyrics_turn_on,
        )
        val action = if (needsConsent) actionStartActivity(consentIntent(context)) else actionRunCallback<ToggleLyricsAction>()
        Box(GlanceModifier.size(dp(40f)).tap(action, label), contentAlignment = Alignment.Center) {
            Box(
                GlanceModifier.size(dp(28f)).cornerRadius(dp(14f)).background(chip),
                contentAlignment = Alignment.Center,
            ) {
                Glyph(if (on) R.drawable.ic_lyrics else R.drawable.ic_lyrics_off, if (on) GlassColors.onArt else GlassColors.onArt2, 17f)
            }
        }
    }
}

@Composable
private fun NothingPlaying(fg: ColorProvider, fg2: ColorProvider) {
    Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
        Glyph(R.drawable.ic_note, fg, 28f)
        Spacer(GlanceModifier.height(dp(6f)))
        val context = LocalContext.current
        Text(context.getString(R.string.nothing_playing), style = text(fg, 14f, FontWeight.Medium))
        Text(context.getString(R.string.open_spotify), style = text(fg2, 12f))
    }
}

private fun consentIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java)
        .putExtra(MainActivity.EXTRA_ASK_CONSENT, true)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

// endregion

// region art style: the cover fills the card

@Composable
private fun ArtContent(track: NowPlaying, data: WidgetData, layout: Layout, visibleHeight: Float) {
    val playing = track.state == PlaybackState.PLAYING
    val lyric = data.lyricLine
    when (layout) {
        Layout.SMALL -> ArtSmall(track, data, playing)
        Layout.MEDIUM -> ArtShort(track, data, playing, lyric)
        Layout.LARGE -> {
            ArtWide(track, data, playing, lyric, roomy = visibleHeight >= 240f)
            LyricsBubble(data.lyricsEnabled, overCover = true, needsConsent = data.lyricsNeedConsent)
        }
    }
}

/** The thin progress line with a tick, between small previous and next buttons. */
@Composable
private fun ArtProgressRow(track: NowPlaying, nowMs: Long) {
    val line = Color.White.toArgb()
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PreviousButton(GlassColors.onArt, 32f, 18f)
        Spacer(GlanceModifier.width(dp(6f)))
        Image(
            ImageProvider(progressLineBitmap(track.fraction(nowMs), line)), null,
            GlanceModifier.defaultWeight().height(dp(18f)), contentScale = ContentScale.FillBounds,
        )
        Spacer(GlanceModifier.width(dp(6f)))
        NextButton(GlassColors.onArt, 32f, 18f)
    }
}

@Composable
private fun ArtTitle(track: NowPlaying, titleSize: Float, artistSize: Float) {
    Column {
        Text(track.title, style = text(GlassColors.onArt, titleSize, FontWeight.Medium), maxLines = 1)
        Text(track.artist.uppercase(), style = text(GlassColors.onArt2, artistSize), maxLines = 1)
    }
}

/** About 2x2: logo, title with a round play button, and the progress line at the bottom. */
@Composable
private fun ArtSmall(track: NowPlaying, data: WidgetData, playing: Boolean) {
    Column(GlanceModifier.fillMaxSize().padding(dp(14f))) {
        Glyph(R.drawable.ic_wave, GlassColors.onArt, 22f)
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.defaultWeight()) { ArtTitle(track, 15f, 11f) }
            Spacer(GlanceModifier.width(dp(8f)))
            RoundPlayButton(playing, 40f)
        }
        Spacer(GlanceModifier.defaultWeight())
        ArtProgressRow(track, data.nowMs)
    }
}

/** About 4x2 and taller: big title, the current lyric line if lyrics are on, a big play button, the progress line. */
@Composable
private fun ArtWide(track: NowPlaying, data: WidgetData, playing: Boolean, lyric: String?, roomy: Boolean) {
    Column(GlanceModifier.fillMaxSize().padding(dp(16f))) {
        Glyph(R.drawable.ic_wave, GlassColors.onArt, 22f)
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                ArtTitle(track, 20f, 12f)
                if (lyric != null) {
                    Text(lyric, modifier = GlanceModifier.padding(top = dp(6f)), style = text(GlassColors.onArt, 14f, FontWeight.Medium), maxLines = if (roomy) 2 else 1)
                }
            }
            Spacer(GlanceModifier.width(dp(10f)))
            RoundPlayButton(playing, if (roomy) 60f else 52f)
        }
        Spacer(GlanceModifier.defaultWeight())
        ArtProgressRow(track, data.nowMs)
    }
}

/** A wide, short widget (about 4x1): title and controls, with the progress line along the bottom. */
@Composable
private fun ArtShort(track: NowPlaying, data: WidgetData, playing: Boolean, lyric: String?) {
    Column(GlanceModifier.fillMaxSize().padding(horizontal = dp(14f), vertical = dp(8f))) {
        Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                Text(track.title, style = text(GlassColors.onArt, 16f, FontWeight.Medium), maxLines = 1)
                if (lyric != null) Text(lyric, style = text(GlassColors.onArt2, 12f), maxLines = 1)
                else Text(track.artist.uppercase(), style = text(GlassColors.onArt2, 11f), maxLines = 1)
            }
            PreviousButton(GlassColors.onArt, 34f, 20f)
            RoundPlayButton(playing, 38f)
            NextButton(GlassColors.onArt, 34f, 20f)
        }
        Image(
            ImageProvider(progressLineBitmap(track.fraction(data.nowMs), Color.White.toArgb(), height = 24)), null,
            GlanceModifier.fillMaxWidth().height(dp(10f)), contentScale = ContentScale.FillBounds,
        )
    }
}

// endregion

// region clean style: a plain card

@Composable
private fun CleanProgress(track: NowPlaying, nowMs: Long, p: CleanPalette) {
    Column(GlanceModifier.fillMaxWidth()) {
        Image(
            ImageProvider(progressBitmap(track.fraction(nowMs), p.fill.toArgb(), p.track.toArgb(), height = 10)), null,
            GlanceModifier.fillMaxWidth().height(dp(3.5f)), contentScale = ContentScale.FillBounds,
        )
        val position = track.positionAt(nowMs)
        Row(GlanceModifier.fillMaxWidth().padding(top = dp(4f))) {
            Text(clock(position), style = text(p.fg2P, 12f), maxLines = 1)
            Spacer(GlanceModifier.defaultWeight())
            Text(clock(track.durationMs), style = text(p.fg2P, 12f), maxLines = 1)
        }
    }
}

@Composable
private fun CleanControls(playing: Boolean, p: CleanPalette, side: Float, middle: Float, gap: Float) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
        PreviousButton(p.fgP, side, side * 0.56f)
        Spacer(GlanceModifier.width(dp(gap)))
        PlayPauseGlyphButton(playing, p.fgP, middle, middle * 0.65f)
        Spacer(GlanceModifier.width(dp(gap)))
        NextButton(p.fgP, side, side * 0.56f)
    }
}

@Composable
private fun CleanContent(track: NowPlaying, data: WidgetData, layout: Layout, visibleWidth: Float, visibleHeight: Float, p: CleanPalette) {
    val playing = track.state == PlaybackState.PLAYING
    val lyric = data.lyricLine
    if (layout == Layout.MEDIUM) {
        CleanShort(track, data, playing, p)
        return
    }
    val small = visibleWidth < 200f
    val roomy = visibleHeight >= 240f
    Column(GlanceModifier.fillMaxSize().padding(dp(if (roomy) 14f else 12f))) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ArtImage(data.art, if (roomy) 60f else 52f, 12f)
            Spacer(GlanceModifier.width(dp(12f)))
            Column(GlanceModifier.defaultWeight()) {
                Text(track.title, style = text(p.fgP, if (small) 15f else if (roomy) 18f else 17f, FontWeight.Bold), maxLines = 1)
                Text(track.artist, style = text(p.fg2P, if (small) 12f else 14f), maxLines = 1)
            }
        }
        if (lyric != null && !small) {
            Text(lyric, modifier = GlanceModifier.padding(top = dp(if (roomy) 8f else 6f)), style = text(p.fgP, 15f, FontWeight.Medium), maxLines = if (roomy) 2 else 1)
        }
        Spacer(GlanceModifier.defaultWeight())
        CleanProgress(track, data.nowMs, p)
        Spacer(GlanceModifier.height(dp(2f)))
        when {
            small -> CleanControls(playing, p, side = 36f, middle = 44f, gap = 8f)
            roomy -> CleanControls(playing, p, side = 46f, middle = 52f, gap = 18f)
            else -> CleanControls(playing, p, side = 44f, middle = 46f, gap = 18f)
        }
    }
}

/** A wide, short widget (about 4x1): art, title and controls, with the thin bar along the bottom. */
@Composable
private fun CleanShort(track: NowPlaying, data: WidgetData, playing: Boolean, p: CleanPalette) {
    Column(GlanceModifier.fillMaxSize().padding(horizontal = dp(12f), vertical = dp(10f))) {
        Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            ArtImage(data.art, 46f, 10f)
            Spacer(GlanceModifier.width(dp(10f)))
            Column(GlanceModifier.defaultWeight()) {
                Text(track.title, style = text(p.fgP, 15f, FontWeight.Bold), maxLines = 1)
                Text(track.artist, style = text(p.fg2P, 12f), maxLines = 1)
            }
            PreviousButton(p.fgP, 36f, 20f)
            PlayPauseGlyphButton(playing, p.fgP, 40f, 26f)
            NextButton(p.fgP, 36f, 20f)
        }
        Image(
            ImageProvider(progressBitmap(track.fraction(data.nowMs), p.fill.toArgb(), p.track.toArgb(), height = 10)), null,
            GlanceModifier.fillMaxWidth().height(dp(3f)), contentScale = ContentScale.FillBounds,
        )
    }
}

// endregion
