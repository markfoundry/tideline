package com.priyanshu.tideline.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import com.priyanshu.tideline.core.LyricTimeline
import com.priyanshu.tideline.core.LyricWindow
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.data.TidelineStore

/** Everything one draw of the widget needs, taken from the store at a single moment. */
data class WidgetData(
    val track: NowPlaying?,
    val art: Bitmap?,
    val backdrop: Bitmap?,
    val lyrics: LyricWindow,
    val hasSyncedLyrics: Boolean,
    val nowMs: Long,
)

class TidelineWidget : GlanceAppWidget() {
    // A few breakpoints, so resizing never wakes the app. The layout is picked from the bucket's size.
    override val sizeMode = SizeMode.Responsive(
        setOf(DpSize(110.dp, 110.dp), DpSize(250.dp, 110.dp), DpSize(250.dp, 160.dp), DpSize(250.dp, 200.dp)),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        TidelineStore.init(context)
        // Decoded once per art change, outside provideContent, and shared by every size bucket.
        var loadedVersion = Long.MIN_VALUE
        var art: Bitmap? = null
        var backdrop: Bitmap? = null

        provideContent {
            // While a session is active, update() does not re-run provideGlance. Reading this revision makes
            // the content recompose whenever refresh() bumps it.
            currentState<Preferences>()[REVISION]

            val track = TidelineStore.nowPlaying
            val version = track?.artVersion ?: -1L
            if (version != loadedVersion) {
                art = decodeDownsampledWidgetBitmap(context, TidelineStore.artFile(context), 2, 250, 250)
                backdrop = decodeDownsampledWidgetBitmap(context, TidelineStore.backdropFile(context), 2, 250, 250)
                loadedVersion = version
            }
            val now = System.currentTimeMillis()
            val lines = TidelineStore.syncedLines()
            val index = track?.let { LyricTimeline.indexAt(it, lines, now) }
            TidelineContent(
                WidgetData(
                    track = track,
                    art = art,
                    backdrop = backdrop,
                    lyrics = LyricTimeline.window(lines, index, NEXT_LINES),
                    hasSyncedLyrics = lines.isNotEmpty(),
                    nowMs = now,
                ),
            )
        }
    }

    companion object {
        private val REVISION = longPreferencesKey("revision")
        private const val NEXT_LINES = 3

        /** Writes a new revision into every widget's state and redraws it. */
        suspend fun refresh(context: Context) {
            val widget = TidelineWidget()
            for (id in GlanceAppWidgetManager(context).getGlanceIds(TidelineWidget::class.java)) {
                updateAppWidgetState(context, id) { it[REVISION] = System.nanoTime() }
                widget.update(context, id)
            }
        }
    }
}

class TidelineWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TidelineWidget()
}
