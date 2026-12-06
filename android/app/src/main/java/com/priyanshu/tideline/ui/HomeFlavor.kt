package com.priyanshu.tideline.ui

import androidx.compose.runtime.Composable

/**
 * What a build flavour adds to the home screen. The `direct` build (GitHub release, sideloading) checks GitHub for
 * a newer release and installs it. The `play` build leaves updating to Google Play and shows an About group instead.
 * Each flavour source set defines `createHomeFlavor`, so the shared code never mentions the updater.
 */
interface HomeFlavor {
    /** The home activity was created. */
    fun onCreate() {}

    /** The home screen became visible or hidden. */
    fun onScreenChanged(visible: Boolean) {}

    /** Shown above the now-playing card, or nothing. */
    @Composable
    fun Banner(dark: Boolean) {}

    /** The last group on the home screen. */
    @Composable
    fun LastGroup(dark: Boolean)
}
