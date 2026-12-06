@file:OptIn(ExperimentalGlanceRemoteViewsApi::class)

package com.priyanshu.tideline.debug

import android.graphics.Bitmap
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.os.bundleOf
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.lifecycle.lifecycleScope
import com.priyanshu.tideline.data.TidelineStore
import com.priyanshu.tideline.widget.TidelineContent
import com.priyanshu.tideline.widget.decodeDownsampledWidgetBitmap
import com.priyanshu.tideline.widget.widgetData
import kotlinx.coroutines.launch

/**
 * Debug only. Draws the widget at the sizes a Galaxy S24 reports, scaled down the way One UI does it, so the
 * layouts can be checked on an emulator. Run the fake player first (it fills the store), then:
 *   adb shell am start -f 0x10008000 -n com.markfoundry.tideline/com.priyanshu.tideline.debug.WidgetPreviewActivity [--ef ratio 1.0]
 * Optional: --es style CARD|ART|CLEAN, --es sizes 2x2,4x2,4x4 (default: all).
 */
class WidgetPreviewActivity : ComponentActivity() {
    private data class Spec(val name: String, val reported: DpSize)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TidelineStore.init(this)
        intent.getStringExtra("style")?.let { com.priyanshu.tideline.Prefs.setWidgetStyle(this, com.priyanshu.tideline.WidgetStyle.valueOf(it)) }
        val ratio = intent.getFloatExtra("ratio", 0.8333f)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF1B1B1B.toInt())
            setPadding(dpPx(16), dpPx(40), dpPx(16), dpPx(16))
        }
        setContentView(ScrollView(this).apply { addView(root) })

        val specs = listOf(
            Spec("2x2", DpSize(201.dp, 227.dp)),
            Spec("4x2", DpSize(429.dp, 227.dp)),
            Spec("4x1", DpSize(429.dp, 105.dp)),
            Spec("4x3", DpSize(429.dp, 330.dp)),
            Spec("4x4", DpSize(429.dp, 436.dp)),
        ).filter { spec -> intent.getStringExtra("sizes")?.split(",")?.contains(spec.name) ?: true }
        lifecycleScope.launch {
            val track = TidelineStore.nowPlaying
            val art = decodeDownsampledWidgetBitmap(this@WidgetPreviewActivity, TidelineStore.artFile(this@WidgetPreviewActivity), 2, 400, 400)
            val backdrop = decodeDownsampledWidgetBitmap(this@WidgetPreviewActivity, TidelineStore.backdropFile(this@WidgetPreviewActivity), 2, 400, 400)
            val data = widgetData(this@WidgetPreviewActivity, track, art, backdrop, System.currentTimeMillis())
            for (spec in specs) addPreview(root, spec, ratio) { TidelineContent(data) }
        }
    }

    private suspend fun addPreview(root: LinearLayout, spec: Spec, ratio: Float, content: @androidx.compose.runtime.Composable () -> Unit) {
        val remoteViews = GlanceRemoteViews()
            .compose(this, spec.reported, appWidgetOptions = bundleOf("hsResizeRatio" to ratio), content = content)
            .remoteViews
        val widthPx = dpPx(spec.reported.width.value)
        val heightPx = dpPx(spec.reported.height.value)
        val view = remoteViews.apply(this, FrameLayout(this))
        // The launcher lays the widget out at the reported size, then shows it scaled down.
        val holder = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams((widthPx * ratio).toInt(), (heightPx * ratio).toInt()).apply { bottomMargin = dpPx(8) }
            clipChildren = true
        }
        view.pivotX = 0f
        view.pivotY = 0f
        view.scaleX = ratio
        view.scaleY = ratio
        holder.addView(view, FrameLayout.LayoutParams(widthPx, heightPx))
        root.addView(TextView(this).apply { text = "${spec.name}  reported ${spec.reported.width.value.toInt()}x${spec.reported.height.value.toInt()} dp  ratio $ratio"; setTextColor(0xFFAAAAAA.toInt()); setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f) })
        root.addView(holder)
    }

    private fun dpPx(dp: Number): Int = (dp.toFloat() * resources.displayMetrics.density).toInt()
}
