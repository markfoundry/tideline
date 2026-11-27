package com.priyanshu.tideline.ui

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableLongStateOf
import androidx.lifecycle.lifecycleScope
import com.priyanshu.tideline.MainActivity
import com.priyanshu.tideline.data.TidelineStore
import com.priyanshu.tideline.media.ControllerPicker
import com.priyanshu.tideline.media.NotificationAccess
import com.priyanshu.tideline.media.PlayerControls
import com.priyanshu.tideline.media.Transport
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Opened by tapping the widget. Full-screen synced lyrics with the same controls. */
class LyricsActivity : ComponentActivity() {
    private val now = mutableLongStateOf(System.currentTimeMillis())
    private var ticker: Job? = null
    private var accessGranted = mutableLongStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        TidelineStore.init(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val actions = LyricsActions(
            onPlayPause = { lifecycleScope.launch { PlayerControls.togglePlayPause(applicationContext) } },
            onNext = { Transport.next(applicationContext) },
            onPrevious = { Transport.previous(applicationContext) },
            onSeek = { ms -> lifecycleScope.launch { PlayerControls.seekTo(applicationContext, ms) } },
            onOpenSpotify = {
                packageManager.getLaunchIntentForPackage(ControllerPicker.SPOTIFY)?.let(::startActivity)
            },
            onOpenSettings = { startActivity(Intent(this, MainActivity::class.java)) },
        )
        setContent {
            TidelineTheme {
                // Re-read whenever the screen comes back, in case access was granted meanwhile.
                accessGranted.longValue
                LyricsScreen(now, NotificationAccess.isGranted(this), actions)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        accessGranted.longValue += 1
        ticker = lifecycleScope.launch {
            while (true) {
                now.longValue = System.currentTimeMillis()
                delay(TICK_MS)
            }
        }
    }

    override fun onStop() {
        ticker?.cancel()
        super.onStop()
    }

    private companion object {
        const val TICK_MS = 100L
    }
}
