package com.priyanshu.tideline

import android.content.Context

/**
 * CARD: a cover card beside the title, lyric line and controls, tinted from the cover. ART: cover art fills the
 * widget. CLEAN: a plain card that follows light and dark mode.
 */
enum class WidgetStyle { CARD, ART, CLEAN }

object Prefs {
    private const val FILE = "tideline"
    private const val ANY_PLAYER = "anyPlayer"
    private const val LYRICS = "lyrics"
    private const val STYLE = "widgetStyle"
    private const val FLOATING = "floatingLyrics"
    private const val OVERLAY_X = "overlayX"
    private const val OVERLAY_Y = "overlayY"
    private const val UPDATE_CHECK = "checkForUpdates"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Spotify only by default, like the macOS app. On, any media session (YouTube Music, a browser, ...) is used. */
    fun anyPlayer(context: Context): Boolean = prefs(context).getBoolean(ANY_PLAYER, false)

    /** Synced lyrics in the widget and lyrics screen. Off means nothing is fetched and the cover art fills the widget. */
    fun lyricsEnabled(context: Context): Boolean = prefs(context).getBoolean(LYRICS, true)

    fun setLyricsEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(LYRICS, value).apply()
    }

    /** A lyric line floating over other apps. Off by default: it needs the "display over other apps" permission. */
    fun floatingLyrics(context: Context): Boolean = prefs(context).getBoolean(FLOATING, false)

    fun setFloatingLyrics(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(FLOATING, value).apply()
    }

    /** Where the user dragged the floating line to, or null if they never did. */
    fun overlayPosition(context: Context): Pair<Int, Int>? {
        val prefs = prefs(context)
        return if (prefs.contains(OVERLAY_X)) prefs.getInt(OVERLAY_X, 0) to prefs.getInt(OVERLAY_Y, 0) else null
    }

    fun setOverlayPosition(context: Context, x: Int, y: Int) {
        prefs(context).edit().putInt(OVERLAY_X, x).putInt(OVERLAY_Y, y).apply()
    }

    /** Card unless the user picked another. A stored choice is kept as it is. */
    fun widgetStyle(context: Context): WidgetStyle = styleFrom(prefs(context).getString(STYLE, null))

    internal fun styleFrom(stored: String?): WidgetStyle =
        WidgetStyle.entries.firstOrNull { it.name == stored } ?: WidgetStyle.CARD

    fun setWidgetStyle(context: Context, style: WidgetStyle) {
        prefs(context).edit().putString(STYLE, style.name).apply()
    }

    /** Look for a newer release at most once a day when the app opens. On by default. */
    fun checkForUpdates(context: Context): Boolean = prefs(context).getBoolean(UPDATE_CHECK, true)

    fun setCheckForUpdates(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(UPDATE_CHECK, value).apply()
    }

    fun setAnyPlayer(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(ANY_PLAYER, value).apply()
    }
}
