package com.priyanshu.tideline.media

/**
 * When the thing that follows playback (the [MediaTracker]) is made, kept and thrown away. Kept apart from Android
 * so the order of events can be tested.
 *
 * The rule that matters: after the notification listener was disconnected, the next connect always makes a new
 * follower. The old one's session listener was registered under an access that has since been taken away or
 * interrupted, and Android does not bring it back to life: it stays silent however long it is kept. Whether access
 * still read as granted at the moment of the disconnect (Android reports that in either order) must not matter.
 */
internal class FollowLifecycle<T : Any>(
    private val create: () -> T,
    private val start: (T) -> Unit,
    private val stop: (T) -> Unit,
) {
    @Volatile
    var current: T? = null
        private set

    // Set by a disconnect that kept the follower (access still read as granted): the next connect replaces it.
    private var stale = false

    /** The process started with access on: follow, without waiting for the listener to be bound. */
    @Synchronized
    fun ensure() {
        if (current == null) begin()
    }

    /** The listener is bound. Starts following, or starts again when a disconnect came before. */
    @Synchronized
    fun connected() {
        if (current != null && !stale) return
        end()
        begin()
    }

    /**
     * The listener is unbound. With access gone the follower is stopped now. With access still on (the system
     * dropped the listener for memory) sessions stay readable, so it keeps going until the listener is back.
     */
    @Synchronized
    fun disconnected(accessGranted: Boolean) {
        if (accessGranted) stale = current != null else end()
    }

    private fun begin() {
        current = create().also(start)
        stale = false
    }

    private fun end() {
        current?.let(stop)
        current = null
        stale = false
    }
}
