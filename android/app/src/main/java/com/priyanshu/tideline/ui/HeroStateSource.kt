package com.priyanshu.tideline.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.priyanshu.tideline.data.TidelineStore

/**
 * The now-playing card's state, read like the lyrics screen reads it: the store's revision, then its track, synced
 * lines and art. [now] is the wall clock; it only feeds the lyric and progress lambdas.
 */
@Composable
fun rememberHeroState(now: State<Long>, lyricsOn: Boolean): HeroState {
    val context = LocalContext.current
    val revision by TidelineStore.changes.collectAsState()
    val track = remember(revision) { TidelineStore.nowPlaying }
    val lines = remember(revision) { TidelineStore.syncedLines() }
    val artVersion = track?.artVersion ?: -1L
    val art = remember(artVersion) { loadImage(TidelineStore.artFile(context)) }
    val backdrop = remember(artVersion) { loadImage(TidelineStore.backdropFile(context)) }
    val lyric = remember(track, lines, lyricsOn) { derivedStateOf { heroLyric(track, lines, now.value, lyricsOn) } }
    return remember(track, lines, art, backdrop, lyricsOn) {
        HeroState(
            track = track,
            art = art,
            backdrop = backdrop,
            hasLyrics = lyricsOn && lines.isNotEmpty(),
            lyric = { lyric.value },
            progress = { track?.fraction(now.value) ?: 0f },
        )
    }
}
