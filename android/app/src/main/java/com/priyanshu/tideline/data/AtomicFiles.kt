package com.priyanshu.tideline.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Replaces a file in one step: the new content goes to a temp file in the same folder, is forced to disk, and is
 * then renamed over the old file. A reader, or a process that dies half way, sees the whole old file or the whole
 * new one, never a half-written one.
 */
object AtomicFiles {
    /** [rename] is only replaced in tests, to stand in for a crash between the write and the rename. */
    fun write(file: File, text: String, rename: (from: File, to: File) -> Boolean = File::renameTo) {
        val temp = File(file.parentFile, file.name + TEMP_SUFFIX)
        try {
            FileOutputStream(temp).use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.fd.sync()
            }
            if (!rename(temp, file)) throw IOException("could not rename ${temp.name} to ${file.name}")
        } finally {
            // After a good rename the temp file is gone already. After a failure it must not be left behind.
            temp.delete()
        }
    }

    const val TEMP_SUFFIX = ".tmp"
}
