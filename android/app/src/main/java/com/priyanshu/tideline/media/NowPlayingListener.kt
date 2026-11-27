package com.priyanshu.tideline.media

import android.service.notification.NotificationListenerService
import android.util.Log

/** The system binds this once the user grants notification access. It is how we may read media sessions. */
class NowPlayingListener : NotificationListenerService() {
    override fun onListenerConnected() {
        Log.i(TAG, "NowPlayingListener.onListenerConnected: connected")
    }

    override fun onListenerDisconnected() {
        Log.i(TAG, "NowPlayingListener.onListenerDisconnected: disconnected")
    }

    private companion object {
        const val TAG = "Tideline"
    }
}
