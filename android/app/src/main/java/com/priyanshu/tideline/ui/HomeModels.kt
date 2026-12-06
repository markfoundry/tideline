package com.priyanshu.tideline.ui

import com.priyanshu.tideline.core.LyricLine
import com.priyanshu.tideline.core.LyricTimeline
import com.priyanshu.tideline.core.NowPlaying

/** The two things a new install has to do before the widget can work. */
enum class SetupStep { NOTIFICATION_ACCESS, ADD_WIDGET }

/** Steps still to do, in order. Empty means setup is finished and the checklist hides. */
fun pendingSetupSteps(accessGranted: Boolean, widgetAdded: Boolean): List<SetupStep> = buildList {
    if (!accessGranted) add(SetupStep.NOTIFICATION_ACCESS)
    if (!widgetAdded) add(SetupStep.ADD_WIDGET)
}

/** What the now-playing card shows. */
sealed interface HeroMode {
    /** No notification access: the card becomes the setup prompt. */
    data object NeedsAccess : HeroMode

    data class Idle(val anyPlayer: Boolean) : HeroMode

    /** [source] is the player's name, shown only when any player can be followed. */
    data class Playing(val track: NowPlaying, val source: String?) : HeroMode
}

/** Access comes first: a track stored before access was revoked is stale and never shown. */
fun heroMode(accessGranted: Boolean, track: NowPlaying?, anyPlayer: Boolean): HeroMode = when {
    !accessGranted -> HeroMode.NeedsAccess
    track == null -> HeroMode.Idle(anyPlayer)
    else -> HeroMode.Playing(track, track.source.takeIf { anyPlayer && it.isNotBlank() })
}

/** The line being sung, like the widget: nothing before the first line, a note for an instrumental gap. */
fun heroLyric(track: NowPlaying?, lines: List<LyricLine>, nowMs: Long, lyricsOn: Boolean): String? {
    if (!lyricsOn || track == null || lines.isEmpty()) return null
    val index = LyricTimeline.indexAt(track, lines, nowMs) ?: return null
    return lines[index].text.ifEmpty { "♪" }
}
