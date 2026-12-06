package com.priyanshu.tideline.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.priyanshu.tideline.Prefs
import com.priyanshu.tideline.R
import com.priyanshu.tideline.core.PlaybackState
import com.priyanshu.tideline.data.TidelineStore
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A draggable lyric line over other apps, for lyrics that stay in view while you use something else. It exists
 * only while it has something to say: switched on, permitted, screen on, a song playing and synced lyrics for it.
 * The tracker calls [sync] whenever any of that may have changed. Everything runs on the main thread.
 */
class FloatingLyrics(context: Context) {
    private val app = context.applicationContext
    private val windowManager = app.getSystemService(WindowManager::class.java)
    private var frame: DragFrame? = null
    private var owner: OverlayOwner? = null
    private var params: WindowManager.LayoutParams? = null

    fun sync() {
        if (shouldShow()) show() else hide()
    }

    fun hide() {
        val view = frame ?: return
        frame = null
        params = null
        runCatching { windowManager.removeView(view) }
        owner?.destroy()
        owner = null
    }

    private fun shouldShow(): Boolean {
        if (!Prefs.floatingLyrics(app) || !Prefs.lyricsEnabled(app) || !Settings.canDrawOverlays(app)) return false
        if (app.getSystemService(PowerManager::class.java)?.isInteractive == false) return false
        val track = TidelineStore.nowPlaying ?: return false
        return track.state == PlaybackState.PLAYING && TidelineStore.syncedLines().isNotEmpty()
    }

    private fun show() {
        if (frame != null) return
        val lifecycle = OverlayOwner()
        val view = DragFrame(app, ::moveBy, ::savePosition)
        view.addView(ComposeView(app).apply { setContent { FloatingLyricsPill(onClose = ::dismiss) } })
        view.setViewTreeLifecycleOwner(lifecycle)
        view.setViewTreeSavedStateRegistryOwner(lifecycle)
        val layout = layoutParams()
        lifecycle.resume()
        try {
            windowManager.addView(view, layout)
        } catch (e: RuntimeException) {
            Log.e(TAG, "FloatingLyrics.show: could not add the overlay: ${e.message}")
            lifecycle.destroy()
            return
        }
        frame = view
        owner = lifecycle
        params = layout
        Log.i(TAG, "FloatingLyrics.show: shown at x=${layout.x} y=${layout.y}")
    }

    /** Turned off from the pill itself: remember it, so the settings switch agrees. */
    private fun dismiss() {
        Prefs.setFloatingLyrics(app, false)
        hide()
    }

    private fun layoutParams(): WindowManager.LayoutParams {
        val metrics = app.resources.displayMetrics
        val width = min((PILL_MAX_WIDTH_DP * metrics.density).toInt(), metrics.widthPixels - (32 * metrics.density).toInt())
        val saved = Prefs.overlayPosition(app)
        val x = saved?.first ?: ((metrics.widthPixels - width) / 2)
        val y = saved?.second ?: (metrics.heightPixels * DEFAULT_TOP_FRACTION).toInt()
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = android.view.Gravity.TOP or android.view.Gravity.START
            this.x = x.coerceIn(0, (metrics.widthPixels - width).coerceAtLeast(0))
            this.y = y.coerceIn(0, (metrics.heightPixels - (PILL_HEIGHT_DP * metrics.density).toInt()).coerceAtLeast(0))
            title = app.getString(R.string.overlay_window_title)
        }
    }

    private fun moveBy(dx: Int, dy: Int) {
        val view = frame ?: return
        val layout = params ?: return
        val metrics = app.resources.displayMetrics
        layout.x = (layout.x + dx).coerceIn(0, (metrics.widthPixels - view.width).coerceAtLeast(0))
        layout.y = (layout.y + dy).coerceIn(0, (metrics.heightPixels - view.height).coerceAtLeast(0))
        runCatching { windowManager.updateViewLayout(view, layout) }
    }

    private fun savePosition() {
        params?.let { Prefs.setOverlayPosition(app, it.x, it.y) }
    }

    private companion object {
        const val TAG = "Tideline"
        const val DEFAULT_TOP_FRACTION = 0.12f
        const val PILL_HEIGHT_DP = 56
    }
}

/**
 * Moves the window with the finger. It watches touches from the outside (raw screen coordinates, because the
 * window itself moves under the finger) and takes over only once the finger has travelled past the touch slop,
 * so a tap still reaches the close button.
 */
private class DragFrame(
    context: Context,
    private val onMove: (dx: Int, dy: Int) -> Unit,
    private val onEnd: () -> Unit,
) : FrameLayout(context) {
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX; downY = event.rawY
                lastX = downX; lastY = downY
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> if (!dragging && hypot(event.rawX - downX, event.rawY - downY) > slop) {
                dragging = true
                lastX = event.rawX; lastY = event.rawY
                return true
            }
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (!dragging && hypot(event.rawX - downX, event.rawY - downY) > slop) dragging = true
                if (dragging) {
                    onMove((event.rawX - lastX).roundToInt(), (event.rawY - lastY).roundToInt())
                    lastX = event.rawX; lastY = event.rawY
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) onEnd()
                dragging = false
            }
        }
        return true
    }
}

/** Compose needs a lifecycle and a saved-state owner on the view tree; a bare overlay window has neither. */
private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val controller = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry

    init {
        controller.performAttach()
        controller.performRestore(null)
    }

    fun resume() {
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}
