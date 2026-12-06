package com.priyanshu.tideline.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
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
import com.priyanshu.tideline.core.LyricsMode
import com.priyanshu.tideline.core.NowPlaying
import com.priyanshu.tideline.core.WidgetLyrics
import com.priyanshu.tideline.BuildConfig
import com.priyanshu.tideline.Prefs
import com.priyanshu.tideline.R
import com.priyanshu.tideline.WidgetStyle
import com.priyanshu.tideline.data.TidelineStore
import com.priyanshu.tideline.media.SelfHeal

/** Everything one draw of the widget needs, taken from the store at a single moment. */
data class WidgetData(
    val track: NowPlaying?,
    val art: Bitmap?,
    val backdrop: Bitmap?,
    val lyrics: LyricWindow,
    val lyricsMode: LyricsMode,
    /** The text for a one-line lyric slot: the line being sung, or the "could not load" message. Null for none. */
    val lyricLine: String?,
    /** What TalkBack reads for the widget as a whole: the track, the lyric line, and what a tap opens. */
    val summary: String,
    val lyricsEnabled: Boolean,
    /** The disclosure is not accepted yet: the lyrics bubble opens the app's prompt instead of flipping the switch. */
    val lyricsNeedConsent: Boolean,
    /** Brightness of the cover, 0 to 1, for the veil behind white text. */
    val brightness: Float,
    val style: WidgetStyle,
    val nowMs: Long,
)

class TidelineWidget : GlanceAppWidget() {
    // The exact size the launcher gives each instance. The layout is chosen from it in WidgetContent.
    override val sizeMode = SizeMode.Exact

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
            if (BuildConfig.DEBUG) {
                val now = SystemClock.elapsedRealtime()
                Log.i("Tideline", "TidelineWidget.provideContent: composed ${now - requestAt} ms after refresh, ${now - eventAt} ms after the player event")
            }

            val track = TidelineStore.nowPlaying
            val version = track?.artVersion ?: -1L
            if (version != loadedVersion) {
                art = decodeDownsampledWidgetBitmap(context, TidelineStore.artFile(context), 2, ART_DP, ART_DP)
                backdrop = decodeDownsampledWidgetBitmap(context, TidelineStore.backdropFile(context), 2, ART_DP, ART_DP)
                loadedVersion = version
            }
            TidelineContent(widgetData(context, track, art, backdrop, System.currentTimeMillis()))
        }
    }

    companion object {
        private val REVISION = longPreferencesKey("revision")

        /** Debug timing: when the player last changed and when the last redraw was requested. */
        @Volatile var eventAt = 0L
        @Volatile private var requestAt = 0L
        private const val NEXT_LINES = 3
        private const val ART_DP = 400

        /** Writes a new revision into every widget's state and redraws it. */
        suspend fun refresh(context: Context) {
            requestAt = SystemClock.elapsedRealtime()
            val widget = TidelineWidget()
            for (id in GlanceAppWidgetManager(context).getGlanceIds(TidelineWidget::class.java)) {
                updateAppWidgetState(context, id) { it[REVISION] = System.nanoTime() }
                widget.update(context, id)
            }
        }
    }
}

/** Everything one draw needs, from the store's current state. Also used by the debug preview screen. */
internal fun widgetData(context: Context, track: NowPlaying?, art: Bitmap?, backdrop: Bitmap?, nowMs: Long): WidgetData {
    val lines = WidgetLyrics.sung(TidelineStore.syncedLines())
    val lyricsEnabled = Prefs.lyricsActive(context)
    val index = track?.let { LyricTimeline.indexAt(it, lines, nowMs) }
    val window = LyricTimeline.window(lines, index, 3)
    val mode = WidgetLyrics.mode(lyricsEnabled, track, TidelineStore.lyrics)
    val lyricLine = WidgetLyrics.slotText(mode, window, context.getString(R.string.lyrics_load_failed))
    return WidgetData(
        track = track,
        art = art,
        backdrop = backdrop,
        lyrics = window,
        lyricsMode = mode,
        lyricLine = lyricLine,
        summary = widgetSummary(context, track, lyricLine),
        lyricsEnabled = lyricsEnabled,
        lyricsNeedConsent = !Prefs.disclosureAccepted(context),
        brightness = ArtTone.brightness(backdrop),
        style = Prefs.widgetStyle(context),
        nowMs = nowMs,
    )
}

/** The widget's own description for TalkBack. The whole widget is one tap target, so it has to say what is on it. */
private fun widgetSummary(context: Context, track: NowPlaying?, lyricLine: String?): String {
    val player = track?.source.orEmpty().ifEmpty { context.getString(R.string.default_player_name) }
    return when {
        track == null -> context.getString(R.string.a11y_widget_idle, player)
        lyricLine.isNullOrBlank() -> context.getString(R.string.a11y_widget_playing, track.title, track.artist, player)
        else -> context.getString(R.string.a11y_widget_playing_with_lyric, track.title, track.artist, lyricLine, player)
    }
}

class TidelineWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TidelineWidget()

    // The system calls this every 30 minutes, which also starts a process that was killed for memory.
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        SelfHeal.run(context)
        super.onUpdate(context, appWidgetManager, appWidgetIds)
    }
}
