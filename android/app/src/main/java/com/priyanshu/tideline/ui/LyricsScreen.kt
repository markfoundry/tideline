package com.priyanshu.tideline.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanshu.tideline.Prefs
import com.priyanshu.tideline.R
import com.priyanshu.tideline.core.LyricLine
import com.priyanshu.tideline.core.LyricTimeline
import com.priyanshu.tideline.core.LyricsMode
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.PlaybackState
import com.priyanshu.tideline.core.WidgetLyrics
import com.priyanshu.tideline.data.TidelineStore
import kotlin.math.abs
import kotlin.math.max

class LyricsActions(
    val onPlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onSeek: (Long) -> Unit,
    val onOpenSpotify: () -> Unit,
    val onOpenSettings: () -> Unit,
)

/** The full-screen companion to the widget: glass backdrop, synced lyrics, cover art when there are none. */
@Composable
fun LyricsScreen(now: State<Long>, accessGranted: Boolean, actions: LyricsActions) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val revision by TidelineStore.changes.collectAsState()
    val track = remember(revision) { TidelineStore.nowPlaying }
    val lines = remember(revision) { TidelineStore.syncedLines() }
    val lyricsMode = remember(revision) { WidgetLyrics.mode(Prefs.lyricsActive(context), track, TidelineStore.lyrics) }
    val artVersion = track?.artVersion ?: -1L
    val art = remember(artVersion) { loadImage(TidelineStore.artFile(context)) }
    val backdrop = remember(artVersion) { loadImage(TidelineStore.backdropFile(context)) }

    Box(Modifier.fillMaxSize().background(Glass.base(dark))) {
        backdrop?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Box(Modifier.fillMaxSize().background(Glass.veil(dark)))
        if (track == null) {
            NothingPlaying(accessGranted, actions, dark)
        } else {
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp)) {
                Header(track, art, showArt = lines.isNotEmpty(), dark = dark)
                Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp)) {
                    if (lines.isNotEmpty()) {
                        key(track.trackId) { LyricsList(track, lines, now, dark, actions.onSeek) }
                    } else {
                        CoverArt(art, dark, lyricsMode)
                    }
                }
                Progress(track, now, dark, actions.onSeek)
                Controls(track, dark, actions)
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

internal fun loadImage(file: java.io.File): ImageBitmap? =
    if (file.exists()) BitmapFactory.decodeFile(file.path)?.asImageBitmap() else null

@Composable
private fun Header(track: NowPlaying, art: ImageBitmap?, showArt: Boolean, dark: Boolean) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (showArt) {
            ArtThumb(art, 56)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(track.title, color = Glass.fg(dark), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = Glass.fg2(dark), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (track.source.isNotEmpty()) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Glass.chip(dark)).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Glass.accent(dark)))
                Spacer(Modifier.width(6.dp))
                Text(track.source, color = Glass.fg(dark), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun ArtThumb(art: ImageBitmap?, size: Int) {
    val shape = RoundedCornerShape(12.dp)
    if (art != null) {
        Image(art, null, Modifier.size(size.dp).clip(shape), contentScale = ContentScale.Crop)
    } else {
        Image(painterResource(R.drawable.art_placeholder), null, Modifier.size(size.dp).clip(shape), contentScale = ContentScale.Crop)
    }
}

@Composable
private fun CoverArt(art: ImageBitmap?, dark: Boolean, lyricsMode: LyricsMode) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = RoundedCornerShape(28.dp)
        val modifier = Modifier.fillMaxWidth(0.86f).aspectRatio(1f).clip(shape)
        if (art != null) Image(art, null, modifier, contentScale = ContentScale.Crop)
        else Image(painterResource(R.drawable.art_placeholder), null, modifier, contentScale = ContentScale.Crop)
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(
                when (lyricsMode) {
                    // Off because the disclosure was never accepted: the Show lyrics switch may well be on.
                    LyricsMode.OFF -> if (Prefs.disclosureAccepted(LocalContext.current)) R.string.lyrics_off_hint else R.string.lyrics_need_consent_hint
                    LyricsMode.PENDING -> R.string.lyrics_loading
                    LyricsMode.FAILED -> R.string.lyrics_load_failed_retrying
                    else -> R.string.lyrics_none_for_track
                },
            ),
            color = Glass.fg2(dark), fontSize = 13.sp,
        )
    }
}

/** One column that glides so the current line sits near the top third, with the other lines dimmed by distance. */
@Composable
private fun LyricsList(track: NowPlaying, lines: List<LyricLine>, now: State<Long>, dark: Boolean, onSeek: (Long) -> Unit) {
    val current by remember(track, lines) { derivedStateOf { LyricTimeline.indexAt(track, lines, now.value) } }
    val target = max(current ?: 0, 0)
    val listState = rememberLazyListState()
    var firstScroll by remember { mutableStateOf(true) }

    LaunchedEffect(target) {
        val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
        if (firstScroll || item == null) {
            listState.scrollToItem(target)
            firstScroll = false
        } else {
            // offset is already measured from the content padding line, which is where the current line should sit
            val delta = item.offset
            listState.animateScrollBy(delta.toFloat(), tween(480, easing = FastOutSlowInEasing))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = maxHeight * 0.26f, bottom = maxHeight * 0.6f),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(0f to Color.Transparent, 0.14f to Color.Black, 0.78f to Color.Black, 1f to Color.Transparent),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            items(lines.size, key = { it }) { index ->
                LyricLineText(lines[index], distance = abs(index - (current ?: -1)), dark = dark) { onSeek(lines[index].startMs) }
            }
        }
    }
}

@Composable
private fun LyricLineText(line: LyricLine, distance: Int, dark: Boolean, onClick: () -> Unit) {
    val target = if (distance == 0) 1f else (0.62f - 0.12f * (distance - 1)).coerceAtLeast(0.22f)
    val alpha by animateFloatAsState(target, tween(350), label = "lineAlpha")
    val scale by animateFloatAsState(if (distance == 0) 1f else 0.86f, tween(350), label = "lineScale")
    Text(
        text = line.text.ifEmpty { "♪" },
        color = Glass.fg(dark),
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                onClickLabel = stringResource(R.string.a11y_seek_to_line), onClick = onClick,
            )
            .padding(vertical = 8.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0.5f)
            },
    )
}

private fun clock(ms: Long): String {
    val total = max(ms, 0) / 1000
    return "%d:%02d".format(total / 60, total % 60)
}

@Composable
private fun Progress(track: NowPlaying, now: State<Long>, dark: Boolean, onSeek: (Long) -> Unit) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val position = track.positionAt(now.value)
    val fraction = dragging ?: track.fraction(now.value)
    val positionLabel = stringResource(R.string.a11y_playback_position)
    Column(Modifier.fillMaxWidth()) {
        Slider(
            value = fraction,
            // TalkBack: "Playback position, 1:05", instead of an unnamed slider at 37 percent.
            modifier = Modifier.semantics {
                contentDescription = positionLabel
                stateDescription = clock((fraction * track.durationMs).toLong())
            },
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { onSeek((it * track.durationMs).toLong()) }
                dragging = null
            },
            colors = SliderDefaults.colors(
                thumbColor = Glass.fg(dark), activeTrackColor = Glass.fg(dark),
                inactiveTrackColor = Glass.chip(dark),
            ),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text(clock(if (dragging != null) (fraction * track.durationMs).toLong() else position), color = Glass.fg2(dark), fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Text("-" + clock(track.durationMs - position), color = Glass.fg2(dark), fontSize = 12.sp)
        }
    }
}

@Composable
private fun Controls(track: NowPlaying, dark: Boolean, actions: LyricsActions) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        ControlIcon(R.drawable.ic_prev, dark, stringResource(R.string.a11y_previous), actions.onPrevious)
        Spacer(Modifier.width(24.dp))
        Box(
            Modifier.size(68.dp).clip(CircleShape).background(Glass.fg(dark)).clickable(role = Role.Button, onClick = actions.onPlayPause),
            contentAlignment = Alignment.Center,
        ) {
            val playing = track.state == PlaybackState.PLAYING
            Image(
                painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                stringResource(if (playing) R.string.a11y_pause else R.string.a11y_play), Modifier.size(34.dp),
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(if (dark) Glass.ink else Color.White),
            )
        }
        Spacer(Modifier.width(24.dp))
        ControlIcon(R.drawable.ic_next, dark, stringResource(R.string.a11y_next), actions.onNext)
    }
}

@Composable
private fun ControlIcon(icon: Int, dark: Boolean, description: String, onClick: () -> Unit) {
    Box(Modifier.size(52.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Image(
            painterResource(icon), description, Modifier.size(30.dp),
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Glass.fg(dark)),
        )
    }
}

@Composable
private fun NothingPlaying(accessGranted: Boolean, actions: LyricsActions, dark: Boolean) {
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(32.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(R.drawable.ic_note), null, Modifier.size(44.dp),
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(Glass.fg(dark)),
        )
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.nothing_playing), color = Glass.fg(dark), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(if (accessGranted) R.string.lyrics_idle_start else R.string.lyrics_idle_needs_access),
            color = Glass.fg2(dark), fontSize = 14.sp,
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = if (accessGranted) actions.onOpenSpotify else actions.onOpenSettings) {
            Text(stringResource(if (accessGranted) R.string.open_spotify else R.string.grant_access))
        }
    }
}
