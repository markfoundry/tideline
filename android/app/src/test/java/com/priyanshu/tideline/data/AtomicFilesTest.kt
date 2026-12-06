package com.priyanshu.tideline.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class AtomicFilesTest {
    @get:Rule val folder = TemporaryFolder()

    private val file get() = File(folder.root, "now.json")
    private val temp get() = File(folder.root, "now.json" + AtomicFiles.TEMP_SUFFIX)

    @Test fun writesANewFileAndLeavesNoTempFile() {
        AtomicFiles.write(file, "first")
        assertEquals("first", file.readText())
        assertFalse(temp.exists())
    }

    @Test fun replacesTheOldContent() {
        AtomicFiles.write(file, "a much longer first version")
        AtomicFiles.write(file, "second")
        assertEquals("second", file.readText())
        assertFalse(temp.exists())
    }

    @Test fun aCrashBetweenTheWriteAndTheRenameLeavesTheOldFileIntact() {
        AtomicFiles.write(file, "old and complete")
        var seenInTemp: String? = null
        assertThrows(IllegalStateException::class.java) {
            AtomicFiles.write(file, "new") { from, _ ->
                seenInTemp = from.readText()
                throw IllegalStateException("process died here")
            }
        }
        assertEquals("the new content was fully in the temp file, not in the real one", "new", seenInTemp)
        assertEquals("old and complete", file.readText())
    }

    @Test fun aRenameThatFailsIsAnErrorAndKeepsTheOldFile() {
        AtomicFiles.write(file, "old")
        assertThrows(IOException::class.java) { AtomicFiles.write(file, "new") { _, _ -> false } }
        assertEquals("old", file.readText())
        assertFalse("the temp file is cleaned up", temp.exists())
    }

    @Test fun theNextWriteAfterAFailureWorks() {
        AtomicFiles.write(file, "old")
        runCatching { AtomicFiles.write(file, "lost") { _, _ -> false } }
        AtomicFiles.write(file, "new")
        assertEquals("new", file.readText())
    }
}
