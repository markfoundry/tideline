package com.priyanshu.tideline.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class Sha256SumsTest {
    private val apk = "a".repeat(64)
    private val zip = "b".repeat(64)

    @Test
    fun findsTheHashForAFileInEitherFormat() {
        val text = "$zip  Tideline-macOS-0.2.0.zip\n$apk *TidelineAndroid-0.2.0.apk\n"
        assertEquals(apk, Sha256Sums.find(text, "TidelineAndroid-0.2.0.apk"))
        assertEquals(zip, Sha256Sums.find(text, "Tideline-macOS-0.2.0.zip"))
    }

    @Test
    fun toleratesWindowsLineEndsDotSlashAndUpperCase() {
        val upper = "ABCDEF0123456789".repeat(4)
        assertEquals(upper.lowercase(), Sha256Sums.find("$upper  ./TidelineAndroid-0.2.0.apk\r\n", "TidelineAndroid-0.2.0.apk"))
    }

    @Test
    fun missingOrMalformedEntriesGiveNull() {
        assertNull(Sha256Sums.find("$zip  Tideline-macOS-0.2.0.zip\n", "TidelineAndroid-0.2.0.apk"))
        assertNull(Sha256Sums.find("", "TidelineAndroid-0.2.0.apk"))
        assertNull(Sha256Sums.find("abc123  TidelineAndroid-0.2.0.apk\n", "TidelineAndroid-0.2.0.apk"))
        assertNull(Sha256Sums.find("$apk  TidelineAndroid-0.2.0.apk.sig\n", "TidelineAndroid-0.2.0.apk"))
    }

    @Test
    fun hashesAFile() {
        val file = File.createTempFile("tideline-sha", ".bin")
        try {
            file.writeText("abc")
            // SHA-256 of "abc", from the FIPS 180-2 test vectors.
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Sha256Sums.hex(file))
        } finally {
            file.delete()
        }
    }
}
