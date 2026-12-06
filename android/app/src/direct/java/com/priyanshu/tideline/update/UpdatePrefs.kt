package com.priyanshu.tideline.update

import android.content.Context
import com.priyanshu.tideline.Prefs

/** The "Check automatically" switch. It lives in the app's usual preferences file, where it always was. */
object UpdatePrefs {
    private const val UPDATE_CHECK = "checkForUpdates"

    /** Look for a newer release at most once a day when the app opens. On by default. */
    fun checkForUpdates(context: Context): Boolean = Prefs.prefs(context).getBoolean(UPDATE_CHECK, true)

    fun setCheckForUpdates(context: Context, value: Boolean) {
        Prefs.prefs(context).edit().putBoolean(UPDATE_CHECK, value).apply()
    }
}
