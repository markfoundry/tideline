package com.priyanshu.tideline.widget

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.unit.ColorProvider
import com.priyanshu.tideline.R
import com.priyanshu.tideline.core.LyricsMode
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.PlaybackState
import com.priyanshu.tideline.ui.Glass
import kotlin.math.min

// The Card style: the macOS widget's layout. A rounded cover card, a backdrop tinted from the cover, white text.

private val CardFg = GlassColors.onArt
private val CardFg2 = ColorProvider(Color.White.copy(alpha = 0.72f))
private val CardPlay = ColorProvider(Color.White)
private val BarFill = Color.White.toArgb()
private val BarTrack = Color.White.copy(alpha = 0.3f).toArgb()

/** The least veil over the blurred backdrop, so the tint is the cover's colour at dusk and never a glare. */
private const val TINT_FLOOR = 0.3f

@Composable
internal fun CardContent(track: NowPlaying, data: WidgetData, visibleWidth: Float, visibleHeight: Float) {
    val playing = track.state == PlaybackState.PLAYING
    // While the lookup for a new track is out, keep the lyric layout (with an empty line) so it does not flip twice.
    // A failed lookup keeps it too, with a line saying so, because it is being tried again.
    val lyricLines = data.lyricsMode == LyricsMode.SYNCED || data.lyricsMode == LyricsMode.PENDING || data.lyricsMode == LyricsMode.FAILED
    val variant = cardVariant(visibleWidth, visibleHeight, lyricLines)
    if (variant == CardVariant.SMALL || variant == CardVariant.COVER) {
        CoverBackdrop(data.art, R.drawable.scrim_bottom, scrimLayers = coverScrimLayers(data.brightness))
    } else {
        TintBackdrop(data.backdrop, data.brightness)
    }
    when (variant) {
        CardVariant.SMALL -> CardSmall(track, data, playing)
        CardVariant.STRIP -> CardStrip(track, data, playing, visibleHeight)
        CardVariant.MEDIUM -> CardMedium(track, data, playing, visibleWidth, visibleHeight)
        CardVariant.TALL -> CardTall(track, data, playing, visibleHeight)
        CardVariant.COVER -> CardCover(track, data, playing, roomy = visibleHeight >= 240f)
    }
    if (variant != CardVariant.SMALL && variant != CardVariant.STRIP) LyricsBubble(data.lyricsEnabled, overCover = variant == CardVariant.COVER)
}

/** The pre-blurred cover as a soft gradient, veiled just enough for white text. */
@Composable
private fun TintBackdrop(backdrop: Bitmap?, brightness: Float) {
    val image = backdrop?.let { ImageProvider(it) } ?: ImageProvider(R.drawable.art_placeholder)
    Image(image, null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
    val veil = Glass.darkVeil.copy(alpha = veilAlpha(brightness, floor = TINT_FLOOR))
    Box(GlanceModifier.fillMaxSize().background(ColorProvider(veil))) {}
    Image(ImageProvider(R.drawable.scrim_card), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
}

// region pieces

@Composable
private fun CardBar(track: NowPlaying, nowMs: Long, thickness: Float = 4f) {
    Image(
        ImageProvider(progressBitmap(track.fraction(nowMs), BarFill, BarTrack)), null,
        GlanceModifier.fillMaxWidth().height(dp(thickness)), contentScale = ContentScale.FillBounds,
    )
}

/** The thin bar with the time played on the left and the time left on the right. */
@Composable
private fun CardProgress(track: NowPlaying, nowMs: Long) {
    Column(GlanceModifier.fillMaxWidth()) {
        CardBar(track, nowMs)
        val position = track.positionAt(nowMs)
        Row(GlanceModifier.fillMaxWidth().padding(top = dp(3f))) {
            Text(clock(position), style = text(CardFg2, 11f, FontWeight.Medium), maxLines = 1)
            Spacer(GlanceModifier.defaultWeight())
            Text(remainingClock(position, track.durationMs), style = text(CardFg2, 11f, FontWeight.Medium), maxLines = 1)
        }
    }
}

/** The white round play button with a dark glyph. */
@Composable
private fun CardPlayButton(playing: Boolean, diameter: Float) {
    Box(
        modifier = GlanceModifier.size(dp(diameter)).cornerRadius(dp(diameter / 2)).background(CardPlay)
            .clickable(actionRunCallback<PlayPauseAction>()),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(if (playing) R.drawable.ic_pause else R.drawable.ic_play, GlassColors.onArtDark, diameter * 0.54f)
    }
}

/** Previous, play or pause, next. Every tap area is at least 40 dp. */
@Composable
private fun CardControls(playing: Boolean, play: Float, gap: Float, side: Float = 40f) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlyphButton(R.drawable.ic_prev, CardFg, actionRunCallback<PreviousAction>(), side, side * 0.62f)
        Spacer(GlanceModifier.width(dp(gap)))
        CardPlayButton(playing, play)
        Spacer(GlanceModifier.width(dp(gap)))
        GlyphButton(R.drawable.ic_next, CardFg, actionRunCallback<NextAction>(), side, side * 0.62f)
    }
}

// endregion

// region layouts

/** The macOS medium widget: cover card on the left, then title, artist, the lyric line, bar and controls. */
@Composable
private fun CardMedium(track: NowPlaying, data: WidgetData, playing: Boolean, visibleWidth: Float, visibleHeight: Float) {
    val inset = 16f
    val side = min(visibleHeight - inset * 2, visibleWidth * 0.42f)
    Row(GlanceModifier.fillMaxSize().padding(horizontal = dp(inset)), verticalAlignment = Alignment.CenterVertically) {
        ArtImage(data.art, side, 18f)
        Spacer(GlanceModifier.width(dp(14f)))
        Column(GlanceModifier.defaultWeight().fillMaxHeight().padding(top = dp(12f), bottom = dp(10f))) {
            // The bubble sits in the corner beside these two lines.
            Text(track.title, modifier = GlanceModifier.padding(end = dp(28f)), style = text(CardFg, 16f, FontWeight.Bold), maxLines = 1)
            Text(track.artist, modifier = GlanceModifier.padding(end = dp(28f)), style = text(CardFg2, 12.5f), maxLines = 1)
            Spacer(GlanceModifier.defaultWeight())
            Text(data.lyricLine.orEmpty(), style = text(CardFg, 14f, FontWeight.Bold), maxLines = 2)
            Spacer(GlanceModifier.defaultWeight())
            CardProgress(track, data.nowMs)
            Row(GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                CardControls(playing, play = 42f, gap = 8f)
            }
        }
    }
}

/** The macOS large widget: a small cover and the title in the header, lyric lines, then bar and controls. */
@Composable
private fun CardTall(track: NowPlaying, data: WidgetData, playing: Boolean, visibleHeight: Float) {
    val room = lyricRoom(visibleHeight)
    Column(GlanceModifier.fillMaxSize().padding(dp(16f))) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ArtImage(data.art, 56f, 13f)
            Spacer(GlanceModifier.width(dp(12f)))
            Column(GlanceModifier.defaultWeight().padding(end = dp(30f))) {
                Text(track.title, style = text(CardFg, 17f, FontWeight.Bold), maxLines = 1)
                Text(track.artist, style = text(CardFg2, 13f), maxLines = 1)
                if (track.album.isNotEmpty()) Text(track.album, style = text(CardFg2, 12f), maxLines = 1)
            }
        }
        Column(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            val lyrics = data.lyrics
            val current = lyrics.current
            if (data.lyricsMode == LyricsMode.FAILED) {
                LyricRow(data.lyricLine.orEmpty(), NEXT_FADE[0])
            } else if (current != null) {
                if (room.previous && lyrics.previous != null) LyricRow(lyrics.previous, 0.45f)
                Text(current, style = text(CardFg, 18f, FontWeight.Bold), maxLines = room.currentLines)
                lyrics.next.take(room.next).forEachIndexed { i, line -> LyricRow(line, NEXT_FADE[i]) }
            } else {
                // Before the first line: what is coming, none of it lit yet.
                lyrics.next.take(room.next + 1).forEachIndexed { i, line -> LyricRow(line, NEXT_FADE[min(i, NEXT_FADE.lastIndex)]) }
            }
        }
        CardProgress(track, data.nowMs)
        Row(GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            CardControls(playing, play = 50f, gap = 18f, side = 44f)
        }
    }
}

private val NEXT_FADE = floatArrayOf(0.6f, 0.45f, 0.3f)

@Composable
private fun LyricRow(line: String, alpha: Float) {
    Text(line, modifier = GlanceModifier.padding(vertical = dp(1f)), style = text(ColorProvider(Color.White.copy(alpha = alpha)), 14.5f, FontWeight.Medium), maxLines = 1)
}

/** No lyric lines (none for this track, or lyrics switched off): the cover fills the widget, text on a scrim. */
@Composable
private fun CardCover(track: NowPlaying, data: WidgetData, playing: Boolean, roomy: Boolean) {
    Column(GlanceModifier.fillMaxSize().padding(horizontal = dp(16f), vertical = dp(14f))) {
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                Text(track.title, style = text(CardFg, if (roomy) 20f else 17f, FontWeight.Bold), maxLines = 1)
                Text(track.artist, style = text(CardFg2, if (roomy) 14f else 13f), maxLines = 1)
            }
            Spacer(GlanceModifier.width(dp(8f)))
            CardControls(playing, play = if (roomy) 50f else 44f, gap = 2f)
        }
        Spacer(GlanceModifier.height(dp(8f)))
        CardProgress(track, data.nowMs)
    }
}

/** About 2x2: the cover, the title and a play button. */
@Composable
private fun CardSmall(track: NowPlaying, data: WidgetData, playing: Boolean) {
    Column(GlanceModifier.fillMaxSize().padding(dp(12f))) {
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                Text(track.title, style = text(CardFg, 15f, FontWeight.Bold), maxLines = 1)
                Text(track.artist, style = text(CardFg2, 12f), maxLines = 1)
            }
            Spacer(GlanceModifier.width(dp(6f)))
            CardPlayButton(playing, 44f)
        }
        Spacer(GlanceModifier.height(dp(10f)))
        CardBar(track, data.nowMs, thickness = 3.5f)
    }
}

/** About 4x1: cover card, title with the lyric line or the artist, controls, and the bar along the bottom. */
@Composable
private fun CardStrip(track: NowPlaying, data: WidgetData, playing: Boolean, visibleHeight: Float) {
    val lyric = data.lyricLine
    Column(GlanceModifier.fillMaxSize().padding(horizontal = dp(12f), vertical = dp(9f))) {
        Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            ArtImage(data.art, (visibleHeight - 34f).coerceIn(40f, 60f), 12f)
            Spacer(GlanceModifier.width(dp(10f)))
            Column(GlanceModifier.defaultWeight()) {
                Text(track.title, style = text(CardFg, 15f, FontWeight.Bold), maxLines = 1)
                Text(lyric ?: track.artist, style = text(CardFg2, 12.5f), maxLines = 1)
            }
            CardControls(playing, play = 42f, gap = 0f)
        }
        Spacer(GlanceModifier.height(dp(5f)))
        CardBar(track, data.nowMs, thickness = 3f)
    }
}

// endregion
