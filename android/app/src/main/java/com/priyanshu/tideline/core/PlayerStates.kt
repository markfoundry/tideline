package com.priyanshu.tideline.core

/** Maps Android's `PlaybackState` codes to ours. Pure Kotlin so it can be unit tested. */
object PlayerStates {
    private const val NONE = 0
    private const val STOPPED = 1
    private const val PAUSED = 2
    private const val PLAYING = 3
    private const val FAST_FORWARDING = 4
    private const val REWINDING = 5
    private const val BUFFERING = 6

    /**
     * Null means there is nothing to show (none or stopped). Codes that only occur mid-transition (connecting,
     * skipping to the next track, an error) keep whatever we showed before, so the play icon does not flash.
     */
    /**
     * How good a candidate a session is: playing beats paused with a title, which beats a session with nothing
     * to show (no state, stopped, or no title). Equal ranks keep the platform's order, which is most recent first.
     */
    fun rank(code: Int, hasTitle: Boolean): Int = when (map(code, null)) {
        PlaybackState.PLAYING -> 2
        null -> 0
        else -> if (hasTitle) 1 else 0
    }

    fun map(code: Int, previous: PlaybackState?): PlaybackState? = when (code) {
        NONE, STOPPED -> null
        PLAYING, BUFFERING, FAST_FORWARDING, REWINDING -> PlaybackState.PLAYING
        PAUSED -> PlaybackState.PAUSED
        else -> previous ?: PlaybackState.PAUSED
    }
}
