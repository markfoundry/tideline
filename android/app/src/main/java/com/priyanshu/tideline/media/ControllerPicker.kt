package com.priyanshu.tideline.media

import android.media.session.MediaController
import android.media.session.PlaybackState as AndroidPlaybackState

object ControllerPicker {
    const val SPOTIFY = "com.spotify.music"

    /** Spotify only unless [anyPlayer]. A playing session wins over a paused one. */
    fun pick(controllers: List<MediaController>, anyPlayer: Boolean): MediaController? {
        val candidates = if (anyPlayer) controllers else controllers.filter { it.packageName == SPOTIFY }
        return candidates.firstOrNull { it.playbackState?.state == AndroidPlaybackState.STATE_PLAYING }
            ?: candidates.firstOrNull()
    }
}
