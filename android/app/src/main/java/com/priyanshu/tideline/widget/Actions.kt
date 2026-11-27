package com.priyanshu.tideline.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.priyanshu.tideline.data.TidelineStore
import com.priyanshu.tideline.media.Transport

// Glance creates these by reflection, so each needs a public no-argument constructor (kept in proguard-rules.pro).

/**
 * Flips the state in the store and redraws the widget first, then tells the player. The widget changes
 * the moment you tap, instead of after the player's own update comes back.
 */
class PlayPauseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        TidelineStore.init(context)
        TidelineStore.togglePlayPause()
        TidelineWidget.refresh(context)
        Transport.playPause(context)
    }
}

class NextAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Transport.next(context)
    }
}

class PreviousAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Transport.previous(context)
    }
}
