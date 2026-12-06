package com.priyanshu.tideline.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FollowLifecycleTest {
    private val events = mutableListOf<String>()
    private var made = 0
    private val lifecycle = FollowLifecycle(
        create = { made += 1; "tracker$made" },
        start = { events += "start $it" },
        stop = { events += "stop $it" },
    )

    @Test fun accessRevokedThenGrantedAgainFollowsAgain() {
        lifecycle.connected()
        lifecycle.disconnected(accessGranted = false)
        assertNull(lifecycle.current)
        lifecycle.connected()
        assertEquals(listOf("start tracker1", "stop tracker1", "start tracker2"), events)
        assertEquals("tracker2", lifecycle.current)
    }

    /** Android can report the disconnect while access still reads as granted. The old tracker is dead all the same. */
    @Test fun aReconnectStartsAgainEvenWhenAccessStillReadAsGrantedAtTheDisconnect() {
        lifecycle.connected()
        lifecycle.disconnected(accessGranted = true)
        assertEquals("sessions stay readable, so it keeps following meanwhile", "tracker1", lifecycle.current)
        lifecycle.connected()
        assertEquals(listOf("start tracker1", "stop tracker1", "start tracker2"), events)
    }

    @Test fun theFirstBindAfterTheProcessStartedDoesNotStartASecondTime() {
        lifecycle.ensure()
        lifecycle.ensure()
        lifecycle.connected()
        lifecycle.connected()
        assertEquals(listOf("start tracker1"), events)
    }

    @Test fun aDisconnectBeforeAnythingStartedLeavesNothingBehind() {
        lifecycle.disconnected(accessGranted = true)
        lifecycle.disconnected(accessGranted = false)
        assertEquals(emptyList<String>(), events)
        lifecycle.ensure()
        lifecycle.connected()
        assertEquals(listOf("start tracker1"), events)
    }
}
