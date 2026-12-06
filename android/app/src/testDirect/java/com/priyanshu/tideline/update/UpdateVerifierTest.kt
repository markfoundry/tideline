package com.priyanshu.tideline.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class UpdateVerifierTest {
    @get:Rule val folder = TemporaryFolder()

    private val apk = "Tideline-0.3.0.apk"
    private val url = "https://github.com/markfoundry/tideline/releases/download/v0.3.0/SHA256SUMS.txt"

    // SHA-256 of "abc", from the FIPS 180-2 test vectors.
    private val abc = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"

    @Test fun theListedHashIsTheOneToCheckAgainst() {
        assertEquals(Checksum.Known(abc), UpdateVerifier.expected(url, apk) { "$abc  $apk\n" })
    }

    @Test fun aReleaseWithoutAChecksumFileIsRefused() {
        var fetched = false
        val result = UpdateVerifier.expected(null, apk) { fetched = true; "" }
        assertEquals(Checksum.Unavailable(UpdateVerifier.NO_CHECKSUMS), result)
        assertFalse(fetched)
    }

    @Test fun aChecksumFileThatCannotBeFetchedIsRefused() {
        val result = UpdateVerifier.expected(url, apk) { throw IOException("HTTP 503") }
        assertEquals(Checksum.Unavailable(UpdateVerifier.FETCH_FAILED), result)
    }

    @Test fun aChecksumFileThatDoesNotListTheApkIsRefused() {
        val result = UpdateVerifier.expected(url, apk) { "$abc  Tideline-macOS-0.3.0.zip\n" }
        assertEquals(Checksum.Unavailable(UpdateVerifier.NOT_LISTED), result)
        assertEquals(Checksum.Unavailable(UpdateVerifier.NOT_LISTED), UpdateVerifier.expected(url, apk) { "" })
    }

    @Test fun everyRefusalSaysTheUpdateWasNotInstalled() {
        for (message in listOf(UpdateVerifier.NO_CHECKSUMS, UpdateVerifier.FETCH_FAILED, UpdateVerifier.NOT_LISTED, UpdateVerifier.MISMATCH)) {
            assertTrue(message, message.contains("not installed"))
        }
    }

    @Test fun aMatchingFileIsAcceptedAndKept() {
        val file = folder.newFile(apk).apply { writeText("abc") }
        assertTrue(UpdateVerifier.accept(file, Checksum.Known(abc.uppercase())))
        assertTrue(file.exists())
    }

    @Test fun aFileThatDoesNotMatchIsRejectedAndDeleted() {
        val file = folder.newFile(apk).apply { writeText("abd") }
        assertFalse(UpdateVerifier.accept(file, Checksum.Known(abc)))
        assertFalse(file.exists())
    }

    @Test fun aMissingFileIsRejected() {
        assertFalse(UpdateVerifier.accept(folder.root.resolve("gone.apk"), Checksum.Known(abc)))
    }
}
