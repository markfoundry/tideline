package com.priyanshu.tideline.ui

import android.content.ActivityNotFoundException

/**
 * Starts the first of [candidates] that this phone can open and returns it, or null when none can. Settings screens
 * are not on every phone (some makers remove or rename them), and starting a missing one throws.
 */
fun <T> startFirst(candidates: List<T>, start: (T) -> Unit): T? {
    for (candidate in candidates) {
        try {
            start(candidate)
            return candidate
        } catch (e: ActivityNotFoundException) {
            continue
        } catch (e: SecurityException) {
            continue
        }
    }
    return null
}
