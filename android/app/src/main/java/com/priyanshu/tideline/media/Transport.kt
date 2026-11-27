package com.priyanshu.tideline.media

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState as AndroidPlaybackState
import com.priyanshu.tideline.Prefs

/**
 * Sends play, pause, next and previous to the player. Works from a widget callback in a fresh process,
 * because it asks the system for the sessions itself instead of relying on the running tracker.
 */
object Transport {
    private fun controller(context: Context): MediaController? {
        val manager = context.getSystemService(MediaSessionManager::class.java) ?: return null
        val component = ComponentName(context, NowPlayingListener::class.java)
        // SecurityException when notification access has not been granted.
        val sessions = runCatching { manager.getActiveSessions(component) }.getOrDefault(emptyList())
        return ControllerPicker.pick(sessions, Prefs.anyPlayer(context))
    }

    fun playPause(context: Context) {
        val controller = controller(context) ?: return
        if (controller.playbackState?.state == AndroidPlaybackState.STATE_PLAYING) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    fun next(context: Context) = controller(context)?.transportControls?.skipToNext()
    fun previous(context: Context) = controller(context)?.transportControls?.skipToPrevious()
    fun seekTo(context: Context, positionMs: Long) = controller(context)?.transportControls?.seekTo(positionMs)
}
