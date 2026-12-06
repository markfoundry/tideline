package com.priyanshu.tideline.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SemVerTest {
    private fun v(text: String) = SemVer.parse(text) ?: error("'$text' did not parse")

    @Test
    fun parsesPlainAndPrefixedVersions() {
        assertEquals("1.2.3", v("1.2.3").toString())
        assertEquals("1.2.3", v("v1.2.3").toString())
        assertEquals("1.2.3", v("V1.2.3").toString())
        assertEquals("1.2.3", v("  v1.2.3\n").toString())
        assertEquals("1.2.0", v("1.2").toString())
        assertEquals("3.0.0", v("3").toString())
        assertEquals("1.2.3", v("1.2.3+build.5").toString())
        assertEquals("0.2.0-rc.1", v("v0.2.0-rc.1+abc").toString())
    }

    @Test
    fun rejectsGarbage() {
        listOf(
            "", "v", "latest", "1.x.3", "1.2.3.4", "1..3", "-1.2.3", "1.2.3-", "1.2.3-rc..1", "1.2.3-rc_1", "1.2.3-01",
            "99999999999999999999.0.0", "v-1",
        ).forEach { assertNull("'$it' should not parse", SemVer.parse(it)) }
    }

    @Test
    fun numbersCompareAsNumbersNotText() {
        assertTrue(v("0.10.0") > v("0.9.0"))
        assertTrue(v("1.2.10") > v("1.2.9"))
        assertTrue(v("1.0.0") > v("0.99.99"))
        assertTrue(v("10.0.0") > v("9.9.9"))
        assertTrue(v("0.1.0") < v("0.1.1"))
    }

    @Test
    fun finalReleaseOutranksItsPrereleases() {
        assertTrue(v("1.0.0") > v("1.0.0-rc.1"))
        assertTrue(v("1.0.0-rc.1") < v("1.0.0"))
        assertTrue(v("1.0.1-rc.1") > v("1.0.0"))
        assertEquals(0, v("1.0.0").compareTo(v("1.0.0")))
    }

    @Test
    fun prereleaseIdentifiersFollowSemverOrder() {
        // The example chain from the semver spec.
        val chain = listOf(
            "1.0.0-alpha", "1.0.0-alpha.1", "1.0.0-alpha.beta", "1.0.0-beta", "1.0.0-beta.2", "1.0.0-beta.11", "1.0.0-rc.1", "1.0.0",
        ).map(::v)
        chain.zipWithNext().forEach { (lower, higher) ->
            assertTrue("$lower should be below $higher", lower < higher)
            assertFalse("$higher should not be below $lower", higher < lower)
        }
        // Text identifiers compare as text, so rc10 sorts before rc2; only whole-number identifiers compare as numbers.
        assertTrue(v("1.0.0-rc10") < v("1.0.0-rc2"))
        assertTrue(v("1.0.0-rc.2") < v("1.0.0-rc.10"))
    }

    @Test
    fun equalityIgnoresPrefixBuildAndMissingParts() {
        assertEquals(v("1.0"), v("v1.0.0"))
        assertEquals(v("1.2.3+a"), v("1.2.3+b"))
        assertTrue(v("1.2.3-rc.1") != v("1.2.3"))
        assertEquals(1, setOf(v("1.0"), v("1.0.0"), v("v1")).size)
    }

    @Test
    fun isPrerelease() {
        assertTrue(v("0.2.0-dryrun").isPrerelease)
        assertFalse(v("0.2.0").isPrerelease)
    }
}
