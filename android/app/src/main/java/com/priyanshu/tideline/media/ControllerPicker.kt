package com.priyanshu.tideline.media

import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState as AndroidPlaybackState
import com.priyanshu.tideline.core.PlayerStates

object ControllerPicker {
    const val SPOTIFY = "com.spotify.music"

    /**
     * Spotify only unless [anyPlayer]. A playing session wins, then a paused one that has a track. Without the
     * second step a stale session listed first (the Google app, say) hides a paused Spotify.
     */
    fun pick(controllers: List<MediaController>, anyPlayer: Boolean): MediaController? {
        val candidates = if (anyPlayer) controllers else controllers.filter { it.packageName == SPOTIFY }
        return candidates.maxByOrNull { rank(it) }
    }

    private fun rank(controller: MediaController): Int {
        val hasTitle = !controller.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank()
        return PlayerStates.rank(controller.playbackState?.state ?: AndroidPlaybackState.STATE_NONE, hasTitle)
    }
}
