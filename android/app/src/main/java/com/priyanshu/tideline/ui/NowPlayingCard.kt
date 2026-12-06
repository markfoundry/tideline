package com.priyanshu.tideline.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanshu.tideline.R
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.PlaybackState

/**
 * What the now-playing card shows. [lyric] and [progress] are read only where they are drawn, so the clock that
 * drives them redraws the lyric line and the progress line, not the whole screen.
 */
class HeroState(
    val track: NowPlaying?,
    val art: ImageBitmap?,
    val backdrop: ImageBitmap?,
    /** Lyrics are on and this track has synced lines, so the card keeps room for them. */
    val hasLyrics: Boolean,
    val lyric: () -> String?,
    val progress: () -> Float,
)

private val CardShape = RoundedCornerShape(28.dp)
private val OnCard = Color.White
private val OnCard2 = Color.White.copy(alpha = 0.82f)

/** The top of the home screen, in the widget's art look. Tapping a playing track opens the lyrics screen. */
@Composable
fun NowPlayingCard(mode: HeroMode, hero: HeroState, canOpenSpotify: Boolean, actions: SettingsActions, modifier: Modifier = Modifier) {
    val playing = mode is HeroMode.Playing
    var box = modifier.fillMaxWidth()
        .shadow(20.dp, CardShape, ambientColor = Glass.dusk[1], spotColor = Glass.dusk[1])
        .clip(CardShape)
    if (playing) box = box.clickable(onClickLabel = stringResource(R.string.a11y_open_lyrics), onClick = actions.onOpenLyrics)
    Box(box) {
        Backdrop(if (playing) hero.backdrop else null)
        Column(Modifier.padding(20.dp)) {
            when (mode) {
                HeroMode.NeedsAccess -> NeedsAccess(actions)
                is HeroMode.Idle -> Idle(mode.anyPlayer, canOpenSpotify, actions)
                is HeroMode.Playing -> Playing(mode, hero, actions)
            }
        }
    }
}

/** The blurred cover, or the dusk gradient, under a scrim that keeps white text readable on any art. */
@Composable
private fun BoxScope.Backdrop(backdrop: ImageBitmap?) {
    if (backdrop != null) {
        Image(backdrop, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        // 0.5 at the top keeps 4.5:1 for the small labels even on a near-white cover.
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.50f), Color.Black.copy(alpha = 0.66f)))))
    } else {
        Box(Modifier.matchParentSize().background(Glass.duskBrush))
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.42f)))))
    }
}

@Composable
private fun CardLabel(text: String, trailing: (@Composable () -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Glyph(R.drawable.ic_wave, OnCard, 18.dp)
        Spacer(Modifier.width(8.dp))
        Text(text, Modifier.weight(1f), color = OnCard2, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        trailing?.invoke()
    }
}

@Composable
private fun ColumnScope.NeedsAccess(actions: SettingsActions) {
    CardLabel(stringResource(R.string.card_setup))
    Spacer(Modifier.height(18.dp))
    Text(stringResource(R.string.card_needs_access_title), color = OnCard, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    Text(
        stringResource(R.string.card_needs_access_body),
        color = OnCard2, fontSize = 14.5.sp, lineHeight = 20.sp,
    )
    Spacer(Modifier.height(18.dp))
    PillButton(stringResource(R.string.grant_access), actions.onOpenAccess, container = Color.White, content = Glass.ink)
}

@Composable
private fun ColumnScope.Idle(anyPlayer: Boolean, canOpenSpotify: Boolean, actions: SettingsActions) {
    CardLabel(stringResource(R.string.now_playing))
    Spacer(Modifier.height(18.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Glyph(R.drawable.ic_note, OnCard, 30.dp)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.nothing_playing), color = OnCard, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(if (anyPlayer) R.string.start_song_any_player else R.string.start_song_spotify),
                color = OnCard2, fontSize = 14.5.sp, lineHeight = 20.sp,
            )
        }
    }
    if (!anyPlayer && canOpenSpotify) {
        Spacer(Modifier.height(18.dp))
        PillButton(stringResource(R.string.open_spotify), actions.onOpenSpotify, container = Color.White, content = Glass.ink)
    }
}

@Composable
private fun ColumnScope.Playing(mode: HeroMode.Playing, hero: HeroState, actions: SettingsActions) {
    val track = mode.track
    val isPlaying = track.state == PlaybackState.PLAYING
    CardLabel(stringResource(if (isPlaying) R.string.now_playing else R.string.paused)) { mode.source?.let { SourceChip(it) } }
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        val artModifier = Modifier.size(76.dp).clip(RoundedCornerShape(16.dp))
        if (hero.art != null) Image(hero.art, null, artModifier, contentScale = ContentScale.Crop)
        else Image(painterResource(R.drawable.art_placeholder), null, artModifier, contentScale = ContentScale.Crop)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title, color = OnCard, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.artist.uppercase(), Modifier.padding(top = 3.dp), color = OnCard2, fontSize = 12.sp,
                letterSpacing = 0.6.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        PlayButton(isPlaying, actions.onPlayPause)
    }
    if (hero.hasLyrics) HeroLyric(hero.lyric)
    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        RoundIcon(R.drawable.ic_prev, stringResource(R.string.a11y_previous), actions.onPrevious)
        ProgressLine(hero.progress, Modifier.weight(1f).height(18.dp))
        RoundIcon(R.drawable.ic_next, stringResource(R.string.a11y_next), actions.onNext)
    }
}

/** Two lines are kept for the lyric, so the card does not change height line by line. */
@Composable
private fun HeroLyric(lyric: () -> String?) {
    AnimatedContent(lyric(), transitionSpec = { fadeIn(tween(280)) togetherWith fadeOut(tween(180)) }, label = "lyric") { line ->
        Text(
            line ?: "♪", Modifier.fillMaxWidth().padding(top = 16.dp),
            color = if (line == null) OnCard2 else OnCard, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold,
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SourceChip(source: String) {
    Row(
        Modifier.padding(start = 8.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.18f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(OnCard))
        Spacer(Modifier.width(6.dp))
        Text(source, color = OnCard, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PlayButton(playing: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(56.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.92f)).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(if (playing) R.drawable.ic_pause else R.drawable.ic_play, Glass.ink, 28.dp, description = stringResource(if (playing) R.string.a11y_pause else R.string.a11y_play))
    }
}

@Composable
private fun RoundIcon(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Glyph(icon, OnCard, 22.dp, description = description)
    }
}

/** The widget's thin line with a tick at the position. */
@Composable
private fun ProgressLine(progress: () -> Float, modifier: Modifier) {
    Canvas(modifier.padding(horizontal = 4.dp)) {
        val mirror = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
        scale(mirror, 1f) {
            val y = size.height / 2
            val stroke = 2.dp.toPx()
            val x = size.width * progress().coerceIn(0f, 1f)
            drawLine(Color.White.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), stroke, StrokeCap.Round)
            drawLine(Color.White, Offset(0f, y), Offset(x, y), stroke, StrokeCap.Round)
            drawLine(Color.White, Offset(x, y - 6.dp.toPx()), Offset(x, y + 6.dp.toPx()), stroke, StrokeCap.Round)
        }
    }
}
