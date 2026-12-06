package com.priyanshu.tideline.overlay

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanshu.tideline.R
import com.priyanshu.tideline.core.LyricTimeline
import com.priyanshu.tideline.data.TidelineStore
import com.priyanshu.tideline.ui.Glass
import com.priyanshu.tideline.widget.textScale
import kotlinx.coroutines.delay

/** The widest the pill gets, in dp. Shared with [FloatingLyrics] so the first position can be centred. */
const val PILL_MAX_WIDTH_DP = 320

/**
 * One lyric line on a dark glass pill, drawn over other apps. It keeps its own clock (the overlay can outlive
 * any screen) but only recomposes when the line changes, so ten ticks a second cost almost nothing.
 */
@Composable
fun FloatingLyricsPill(onClose: () -> Unit) {
    val revision by TidelineStore.changes.collectAsState()
    val track = remember(revision) { TidelineStore.nowPlaying }
    val lines = remember(revision) { TidelineStore.syncedLines() }
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now.longValue = System.currentTimeMillis()
            delay(TICK_MS)
        }
    }
    val line by remember(track, lines) {
        derivedStateOf {
            val index = track?.let { LyricTimeline.indexAt(it, lines, now.longValue) }
            if (index == null) NOTE else lines[index].text.ifEmpty { NOTE }
        }
    }

    // The line follows the user's text size up to MAX_TEXT_SCALE, and the pill grows with it instead of clipping.
    val density = LocalDensity.current
    val capped = remember(density) { Density(density.density, textScale(density.fontScale)) }
    CompositionLocalProvider(LocalDensity provides capped) { Pill(line, onClose) }
}

@Composable
private fun Pill(line: String, onClose: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    val closeLabel = stringResource(R.string.a11y_close_floating_lyrics)
    Row(
        Modifier.widthIn(max = PILL_MAX_WIDTH_DP.dp).fillMaxWidth().heightIn(min = 56.dp)
            .clip(shape).background(Glass.darkVeil.copy(alpha = 0.88f)).border(1.dp, Color.White.copy(alpha = 0.14f), shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).padding(start = 20.dp, top = 6.dp, bottom = 6.dp), contentAlignment = Alignment.CenterStart) {
            AnimatedContent(
                targetState = line,
                transitionSpec = {
                    (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                },
                label = "lyric line",
            ) { text ->
                BasicText(
                    text,
                    style = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Start),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = onClose)
                .semantics { contentDescription = closeLabel },
            contentAlignment = Alignment.Center,
        ) {
            BasicText("×", style = TextStyle(color = Color.White.copy(alpha = 0.62f), fontSize = 22.sp))
        }
    }
}

private const val TICK_MS = 100L
private const val NOTE = "♪"
