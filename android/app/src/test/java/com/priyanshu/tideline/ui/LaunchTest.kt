package com.priyanshu.tideline.ui

import android.content.ActivityNotFoundException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class LaunchTest {
    private val tried = mutableListOf<String>()

    private fun start(missing: Set<String>, forbidden: Set<String> = emptySet()): (String) -> Unit = { page ->
        tried += page
        if (page in missing) throw ActivityNotFoundException()
        if (page in forbidden) throw SecurityException()
    }

    @Test fun theFirstPageThatExistsIsOpened() {
        assertEquals("own page", startFirst(listOf("own page", "all apps"), start(missing = emptySet())))
        assertEquals(listOf("own page"), tried)
    }

    @Test fun aMissingPageFallsBackToTheNextInsteadOfCrashing() {
        assertEquals("all apps", startFirst(listOf("own page", "all apps"), start(missing = setOf("own page"))))
        assertEquals(listOf("own page", "all apps"), tried)
    }

    @Test fun aPageTheAppMayNotOpenFallsBackToo() {
        assertEquals("all apps", startFirst(listOf("own page", "all apps"), start(missing = emptySet(), forbidden = setOf("own page"))))
    }

    @Test fun whenNoPageExistsTheCallerIsTold() {
        assertNull(startFirst(listOf("own page", "all apps"), start(missing = setOf("own page", "all apps"))))
        assertEquals(listOf("own page", "all apps"), tried)
    }

    @Test fun otherFailuresAreNotHidden() {
        assertThrows(IllegalStateException::class.java) { startFirst(listOf("own page")) { throw IllegalStateException("bug") } }
    }
}
