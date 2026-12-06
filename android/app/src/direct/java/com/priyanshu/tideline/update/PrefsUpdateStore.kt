package com.priyanshu.tideline.update

import android.content.Context

/** Keeps the update check's ETag, cached release and last-check time in SharedPreferences. */
class PrefsUpdateStore(context: Context) : UpdateStore {
    private val prefs = context.applicationContext.getSharedPreferences("tideline_updates", Context.MODE_PRIVATE)

    override var etag: String?
        get() = prefs.getString(ETAG, null)
        set(value) = prefs.edit().putOrRemove(ETAG, value).apply()

    override var body: String?
        get() = prefs.getString(BODY, null)
        set(value) = prefs.edit().putOrRemove(BODY, value).apply()

    override var lastCheckMs: Long?
        get() = if (prefs.contains(LAST_CHECK)) prefs.getLong(LAST_CHECK, 0) else null
        set(value) = prefs.edit().apply { if (value == null) remove(LAST_CHECK) else putLong(LAST_CHECK, value) }.apply()

    private fun android.content.SharedPreferences.Editor.putOrRemove(key: String, value: String?) =
        if (value == null) remove(key) else putString(key, value)

    private companion object {
        const val ETAG = "etag"
        const val BODY = "body"
        const val LAST_CHECK = "lastCheckMs"
    }
}
