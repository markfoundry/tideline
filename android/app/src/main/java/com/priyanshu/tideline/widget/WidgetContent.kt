package com.priyanshu.tideline.widget

import android.content.Intent
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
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
import com.priyanshu.tideline.R
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.PlaybackState
import com.priyanshu.tideline.ui.LyricsActivity
import kotlin.math.abs
import kotlin.math.max

private enum class Layout { SMALL, MEDIUM, LARGE }

private fun clock(ms: Long): String {
    val total = max(ms, 0) / 1000
    return "%d:%02d".format(total / 60, total % 60)
}

@Composable
fun TidelineContent(data: WidgetData) {
    val size = LocalSize.current
    val context = LocalContext.current
    val layout = when {
        size.height >= 200.dp -> Layout.LARGE
        size.width >= 200.dp -> Layout.MEDIUM
        else -> Layout.SMALL
    }
    val track = data.track
    // No lyrics: let the cover art fill the widget instead of leaving an empty lyrics area.
    val cover = track != null && !data.hasSyncedLyrics && layout != Layout.SMALL

    Box(
        modifier = GlanceModifier.fillMaxSize().appWidgetBackground()
            .cornerRadius(android.R.dimen.system_app_widget_background_radius)
            .clickable(actionStartActivity(Intent(context, LyricsActivity::class.java))),
    ) {
        if (cover) CoverBackdrop(data.art) else GlassBackdrop(data.backdrop)
        when {
            track == null -> NothingPlaying()
            cover && layout == Layout.LARGE -> CoverLarge(track)
            cover -> CoverMedium(track, tall = size.height >= 150.dp)
            layout == Layout.SMALL -> SmallLayout(track, data)
            layout == Layout.LARGE -> LargeLayout(track, data)
            else -> MediumLayout(track, data, tall = size.height >= 150.dp)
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

private fun text(color: ColorProvider, size: Float, weight: FontWeight = FontWeight.Normal) =
    TextStyle(color = color, fontSize = size.sp, fontWeight = weight)

@Composable
private fun ArtImage(art: Bitmap?, size: Dp, radius: Dp) {
    val image = art?.let { ImageProvider(it) } ?: ImageProvider(R.drawable.art_placeholder)
    Image(image, null, GlanceModifier.size(size).cornerRadius(radius), contentScale = ContentScale.Crop)
}

@Composable
private fun SourceTag(track: NowPlaying, color: ColorProvider) {
    if (track.source.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(GlanceModifier.size(6.dp).cornerRadius(3.dp).background(GlassColors.spotifyGreen)) {}
        Spacer(GlanceModifier.width(4.dp))
        Text(track.source, style = text(color, 10f, FontWeight.Medium), maxLines = 1)
    }
}

@Composable
private fun TitleBlock(track: NowPlaying, fg: ColorProvider, fg2: ColorProvider, titleSize: Float = 14f, showAlbum: Boolean = false) {
    Column {
        Text(track.title, style = text(fg, titleSize, FontWeight.Medium), maxLines = 1)
        Text(track.artist, style = text(fg2, 12f), maxLines = 1)
        if (showAlbum) Text(track.album, style = text(fg2, 12f), maxLines = 1)
    }
}

@Composable
private fun Glyph(@DrawableRes icon: Int, tint: ColorProvider, size: Dp) {
    Image(ImageProvider(icon), null, GlanceModifier.size(size), colorFilter = ColorFilter.tint(tint))
}

@Composable
private fun PlayButton(playing: Boolean, diameter: Dp, fill: ColorProvider, icon: ColorProvider) {
    Box(
        modifier = GlanceModifier.size(diameter).cornerRadius(diameter / 2).background(fill)
            .clickable(actionRunCallback<PlayPauseAction>()),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(if (playing) R.drawable.ic_pause else R.drawable.ic_play, icon, diameter * 0.5f)
    }
}

@Composable
private fun SideButton(@DrawableRes icon: Int, tint: ColorProvider, action: androidx.glance.action.Action) {
    Box(GlanceModifier.size(36.dp).clickable(action), contentAlignment = Alignment.Center) { Glyph(icon, tint, 22.dp) }
}

@Composable
private fun Controls(playing: Boolean, fg: ColorProvider, fill: ColorProvider, icon: ColorProvider, playSize: Dp = 40.dp) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
        SideButton(R.drawable.ic_prev, fg, actionRunCallback<PreviousAction>())
        Spacer(GlanceModifier.width(12.dp))
        PlayButton(playing, playSize, fill, icon)
        Spacer(GlanceModifier.width(12.dp))
        SideButton(R.drawable.ic_next, fg, actionRunCallback<NextAction>())
    }
}

@Composable
private fun Progress(track: NowPlaying, nowMs: Long, fg: ColorProvider, track2: ColorProvider, times: Boolean, timeColor: ColorProvider) {
    Column(GlanceModifier.fillMaxWidth()) {
        LinearProgressIndicator(progress = track.fraction(nowMs), modifier = GlanceModifier.fillMaxWidth(), color = fg, backgroundColor = track2)
        if (times) {
            val position = track.positionAt(nowMs)
            Row(GlanceModifier.fillMaxWidth().padding(top = 2.dp)) {
                Text(clock(position), style = text(timeColor, 10f), maxLines = 1)
                Spacer(GlanceModifier.defaultWeight())
                Text("-" + clock(track.durationMs - position), style = text(timeColor, 10f), maxLines = 1)
            }
        }
    }
}

@Composable
private fun NothingPlaying() {
    Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
        Glyph(R.drawable.ic_note, GlassColors.fg, 26.dp)
        Spacer(GlanceModifier.height(6.dp))
        Text("Nothing playing", style = text(GlassColors.fg, 13f, FontWeight.Medium))
        Text("Open Spotify", style = text(GlassColors.fg2, 11f))
    }
}

// endregion

// region glass layouts

@Composable
private fun SmallLayout(track: NowPlaying, data: WidgetData) {
    Column(GlanceModifier.fillMaxSize().padding(10.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            ArtImage(data.art, 48.dp, 12.dp)
            Spacer(GlanceModifier.defaultWeight())
            SourceTag(track, GlassColors.fg)
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(GlanceModifier.defaultWeight()) {
                TitleBlock(track, GlassColors.fg, GlassColors.fg2, titleSize = 13f)
            }
            PlayButton(track.state == PlaybackState.PLAYING, 34.dp, GlassColors.chip, GlassColors.fg)
        }
    }
}

@Composable
private fun MediumLayout(track: NowPlaying, data: WidgetData, tall: Boolean) {
    val side = if (tall) 110.dp else 88.dp
    Row(GlanceModifier.fillMaxSize().padding(10.dp)) {
        ArtImage(data.art, side, 14.dp)
        Spacer(GlanceModifier.width(12.dp))
        Column(GlanceModifier.defaultWeight().fillMaxSize()) {
            TitleBlock(track, GlassColors.fg, GlassColors.fg2)
            if (tall) {
                // Room for the current line plus what comes next, dimmed by distance.
                val center = data.lyrics.currentIndex ?: -1
                data.lyrics.rows.filter { it.id >= center }.take(3).forEach { row ->
                    val color = if (row.isCurrent) GlassColors.fg else GlassColors.fgFaded(max(0.4f, 0.8f - 0.2f * abs(row.id - center)))
                    Text(
                        row.text, modifier = GlanceModifier.padding(top = 3.dp),
                        style = text(color, 12f, if (row.isCurrent) FontWeight.Bold else FontWeight.Medium), maxLines = 1,
                    )
                }
            } else {
                Text(
                    data.lyrics.current ?: track.album, modifier = GlanceModifier.padding(top = 3.dp),
                    style = text(if (data.lyrics.current == null) GlassColors.fg2 else GlassColors.fg, 12f, FontWeight.Medium),
                    maxLines = 1,
                )
            }
            Spacer(GlanceModifier.defaultWeight())
            if (tall) {
                Progress(track, data.nowMs, GlassColors.fg, GlassColors.chip, times = false, timeColor = GlassColors.fg2)
                Spacer(GlanceModifier.height(4.dp))
            }
            Controls(track.state == PlaybackState.PLAYING, GlassColors.fg, GlassColors.fg, GlassColors.onFg, playSize = 34.dp)
        }
    }
}

@Composable
private fun LargeLayout(track: NowPlaying, data: WidgetData) {
    // A 4x2 widget is about 220dp tall: drop the album line and the time labels so three lyric rows still fit.
    val roomy = LocalSize.current.height >= 240.dp
    Column(GlanceModifier.fillMaxSize().padding(12.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            ArtImage(data.art, if (roomy) 60.dp else 46.dp, if (roomy) 12.dp else 10.dp)
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                TitleBlock(track, GlassColors.fg, GlassColors.fg2, titleSize = 15f, showAlbum = roomy)
            }
            SourceTag(track, GlassColors.fg)
        }
        Column(GlanceModifier.defaultWeight().fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val center = data.lyrics.currentIndex ?: -1
            val rows = if (roomy) data.lyrics.rows else data.lyrics.rows.filter { it.id in (center - 1)..(center + 2) }
            rows.forEach { row ->
                val color = if (row.isCurrent) GlassColors.fg else GlassColors.fgFaded(max(0.35f, 0.85f - 0.2f * abs(row.id - center)))
                Text(
                    row.text, modifier = GlanceModifier.padding(vertical = 1.dp),
                    style = text(color, if (row.isCurrent) 16f else 13f, if (row.isCurrent) FontWeight.Bold else FontWeight.Medium),
                    maxLines = 1,
                )
            }
        }
        Progress(track, data.nowMs, GlassColors.fg, GlassColors.chip, times = roomy, timeColor = GlassColors.fg2)
        Spacer(GlanceModifier.height(if (roomy) 6.dp else 4.dp))
        Controls(track.state == PlaybackState.PLAYING, GlassColors.fg, GlassColors.fg, GlassColors.onFg, playSize = if (roomy) 40.dp else 34.dp)
    }
}

// endregion

// region cover layouts (no lyrics)

@Composable
private fun Chip(label: String) {
    Box(GlanceModifier.background(GlassColors.onArtChipBg).cornerRadius(10.dp).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Text(label, style = text(GlassColors.onArt, 10f, FontWeight.Medium), maxLines = 1)
    }
}

@Composable
private fun CoverMedium(track: NowPlaying, tall: Boolean) {
    Column(GlanceModifier.fillMaxSize().padding(12.dp)) {
        Row(GlanceModifier.fillMaxWidth()) {
            Chip(track.source.ifEmpty { "Now playing" })
            Spacer(GlanceModifier.defaultWeight())
            Chip("No lyrics")
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(GlanceModifier.defaultWeight()) {
                TitleBlock(track, GlassColors.onArt, GlassColors.onArt2, titleSize = 16f)
            }
            Row(
                GlanceModifier.background(GlassColors.onArtPill).cornerRadius(22.dp).padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SideButton(R.drawable.ic_prev, GlassColors.onArt, actionRunCallback<PreviousAction>())
                PlayButton(track.state == PlaybackState.PLAYING, 34.dp, GlassColors.onArt, GlassColors.onArtDark)
                SideButton(R.drawable.ic_next, GlassColors.onArt, actionRunCallback<NextAction>())
            }
        }
        if (tall) Spacer(GlanceModifier.height(6.dp))
    }
}

@Composable
private fun CoverLarge(track: NowPlaying) {
    Column(GlanceModifier.fillMaxSize().padding(14.dp)) {
        Row(GlanceModifier.fillMaxWidth()) {
            Chip(track.source.ifEmpty { "Now playing" })
            Spacer(GlanceModifier.defaultWeight())
            Chip("No lyrics")
        }
        Spacer(GlanceModifier.defaultWeight())
        TitleBlock(track, GlassColors.onArt, GlassColors.onArt2, titleSize = 20f, showAlbum = true)
        Spacer(GlanceModifier.height(8.dp))
        Progress(track, System.currentTimeMillis(), GlassColors.onArt, GlassColors.onArtChipBg, times = true, timeColor = GlassColors.onArt2)
        Spacer(GlanceModifier.height(6.dp))
        Controls(track.state == PlaybackState.PLAYING, GlassColors.onArt, GlassColors.onArt, GlassColors.onArtDark)
    }
}

// endregion
