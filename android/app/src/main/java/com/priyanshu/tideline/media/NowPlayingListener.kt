package com.priyanshu.tideline.media

import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.util.Log
import com.priyanshu.tideline.widget.TidelineWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The system binds this once the user grants notification access, which is what lets us read media
 * sessions. It posts nothing and needs no foreground notification.
 */
class NowPlayingListener : NotificationListenerService() {
    override fun onListenerConnected() {
        Log.i(TAG, "NowPlayingListener.onListenerConnected: connected")
        TrackerHolder.start(applicationContext)
    }

    override fun onListenerDisconnected() {
        Log.i(TAG, "NowPlayingListener.onListenerDisconnected: disconnected")
        // Sessions stay readable while access is granted, so only stop following when it was taken away.
        if (!NotificationAccess.isGranted(this)) {
            TrackerHolder.stop()
            TrackerHolder.forget(applicationContext)
            CoroutineScope(Dispatchers.Main).launch { runCatching { TidelineWidget.refresh(applicationContext) } }
        }
        // Ask the system to bind us again (it may have been killed for memory).
        runCatching { requestRebind(ComponentName(this, NowPlayingListener::class.java)) }
    }

    private companion object {
        const val TAG = "Tideline"
    }
}
