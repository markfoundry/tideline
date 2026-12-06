package com.priyanshu.tideline.media

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtFollowerTest {
    /** A player session as the tracker sees it: a run of metadata snapshots. Records which ones loaded the art. */
    private class FakeSession {
        private val follower = ArtFollower()
        val loads = mutableListOf<String>()

        fun publish(trackId: String, bitmap: String? = null, uri: String? = null) {
            val source = ArtSource(bitmap, uri)
            if (follower.shouldLoad(trackId, source)) loads += "$trackId:${bitmap ?: uri ?: "none"}"
        }
    }

    @Test fun artThatArrivesAfterTheFirstSnapshotIsLoaded() {
        val session = FakeSession()
        session.publish("t1")
        session.publish("t1")
        session.publish("t1", bitmap = "640x640:abc")
        assertEquals(listOf("t1:none", "t1:640x640:abc"), session.loads)
    }

    @Test fun aLateArtUriIsLoadedToo() {
        val session = FakeSession()
        session.publish("t1")
        session.publish("t1", uri = "content://player/art/1")
        assertEquals(listOf("t1:none", "t1:content://player/art/1"), session.loads)
    }

    @Test fun theSameArtIsLoadedOnceHoweverOftenThePlayerRepeatsIt() {
        val session = FakeSession()
        repeat(15) { session.publish("t1", bitmap = "640x640:abc") }
        assertEquals(listOf("t1:640x640:abc"), session.loads)
    }

    @Test fun aSharperCoverReplacesTheFirstOne() {
        val session = FakeSession()
        session.publish("t1", bitmap = "64x64:low")
        session.publish("t1", bitmap = "640x640:high")
        assertEquals(listOf("t1:64x64:low", "t1:640x640:high"), session.loads)
    }

    @Test fun artVanishingMidTrackKeepsTheCover() {
        val session = FakeSession()
        session.publish("t1", bitmap = "640x640:abc")
        session.publish("t1")
        session.publish("t1", bitmap = "640x640:abc")
        assertEquals(listOf("t1:640x640:abc"), session.loads)
    }

    @Test fun everyNewTrackLoadsEvenWithTheSameArt() {
        val session = FakeSession()
        session.publish("t1", bitmap = "640x640:abc")
        session.publish("t2", bitmap = "640x640:abc")
        session.publish("t1", bitmap = "640x640:abc")
        assertEquals(listOf("t1:640x640:abc", "t2:640x640:abc", "t1:640x640:abc"), session.loads)
    }
}
