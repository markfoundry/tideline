package com.priyanshu.tideline.media

import android.content.Context
import com.priyanshu.tideline.data.TidelineStore
import com.priyanshu.tideline.widget.TidelineWidget

/**
 * Controls shared by the widget and the lyrics screen. Each changes the stored state and redraws first,
 * then tells the player, so the UI responds at once instead of after the player's own update.
 */
object PlayerControls {
    suspend fun togglePlayPause(context: Context) {
        TidelineStore.init(context)
        TidelineStore.togglePlayPause()
        TrackerHolder.tracker?.syncOverlay()
        TidelineWidget.refresh(context)
        Transport.playPause(context)
    }

    suspend fun seekTo(context: Context, positionMs: Long) {
        TidelineStore.init(context)
        TidelineStore.nowPlaying?.let {
            TidelineStore.setNowPlaying(it.copy(positionMs = positionMs, positionAtMs = System.currentTimeMillis()))
        }
        TidelineWidget.refresh(context)
        Transport.seekTo(context, positionMs)
    }
}
