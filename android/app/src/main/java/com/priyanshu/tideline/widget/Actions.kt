package com.priyanshu.tideline.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.priyanshu.tideline.Prefs
import com.priyanshu.tideline.media.PlayerControls
import com.priyanshu.tideline.media.TrackerHolder
import com.priyanshu.tideline.media.Transport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Glance creates these by reflection, so each needs a public no-argument constructor (kept in proguard-rules.pro).

/**
 * Flips the state in the store and redraws the widget first, then tells the player. The widget changes
 * the moment you tap, instead of after the player's own update comes back.
 */
class PlayPauseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        PlayerControls.togglePlayPause(context)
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

/**
 * The lyrics bubble: flips the Show lyrics setting and redraws at once, then lets the tracker fetch lyrics for the
 * current track or drop them, the same way the switch in the app does.
 */
class ToggleLyricsAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Prefs.setLyricsEnabled(context, !Prefs.lyricsEnabled(context))
        TidelineWidget.refresh(context)
        withContext(Dispatchers.Main) { TrackerHolder.tracker?.onLyricsSettingChanged() }
    }
}
