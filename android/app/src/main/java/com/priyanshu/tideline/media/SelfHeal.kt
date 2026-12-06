package com.priyanshu.tideline.media

import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.util.Log

/**
 * Android kills this process for memory now and then, and it does not always bring the notification listener
 * back. Until something runs again the widget keeps its last picture, so every start of the process (a widget
 * update, a tap, opening the app) asks for the listener to be bound and reads the live media session.
 */
object SelfHeal {
    fun run(context: Context) {
        val app = context.applicationContext
        if (!NotificationAccess.isGranted(app)) {
            // Off the main thread (this runs in Application.onCreate). The widget is redrawn once the song is
            // dropped, so it shows "Nothing playing" instead of a song we cannot follow.
            TrackerHolder.forget(app)
            return
        }
        runCatching { NotificationListenerService.requestRebind(ComponentName(app, NowPlayingListener::class.java)) }
            .onFailure { Log.w(TAG, "SelfHeal.run: requestRebind failed: ${it.message}") }
        // Sessions can be read without the listener being bound, so the widget does not wait for the rebind.
        TrackerHolder.start(app)
        Log.i(TAG, "SelfHeal.run: tracker running")
    }

    private const val TAG = "Tideline"
}
