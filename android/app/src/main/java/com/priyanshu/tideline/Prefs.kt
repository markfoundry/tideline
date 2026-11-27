package com.priyanshu.tideline

import android.content.Context

object Prefs {
    private const val FILE = "tideline"
    private const val ANY_PLAYER = "anyPlayer"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Spotify only by default, like the macOS app. On, any media session (YouTube Music, a browser, ...) is used. */
    fun anyPlayer(context: Context): Boolean = prefs(context).getBoolean(ANY_PLAYER, false)

    fun setAnyPlayer(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(ANY_PLAYER, value).apply()
    }
}
