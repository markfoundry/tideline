package com.priyanshu.tideline

import android.content.Context

/** ART: cover art fills the widget. CLEAN: a plain card that follows light and dark mode. */
enum class WidgetStyle { ART, CLEAN }

object Prefs {
    private const val FILE = "tideline"
    private const val ANY_PLAYER = "anyPlayer"
    private const val LYRICS = "lyrics"
    private const val STYLE = "widgetStyle"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Spotify only by default, like the macOS app. On, any media session (YouTube Music, a browser, ...) is used. */
    fun anyPlayer(context: Context): Boolean = prefs(context).getBoolean(ANY_PLAYER, false)

    /** Synced lyrics in the widget and lyrics screen. Off means nothing is fetched and the cover art fills the widget. */
    fun lyricsEnabled(context: Context): Boolean = prefs(context).getBoolean(LYRICS, true)

    fun setLyricsEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(LYRICS, value).apply()
    }

    fun widgetStyle(context: Context): WidgetStyle =
        runCatching { WidgetStyle.valueOf(prefs(context).getString(STYLE, null).orEmpty()) }.getOrDefault(WidgetStyle.ART)

    fun setWidgetStyle(context: Context, style: WidgetStyle) {
        prefs(context).edit().putString(STYLE, style.name).apply()
    }

    fun setAnyPlayer(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(ANY_PLAYER, value).apply()
    }
}
