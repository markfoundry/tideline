package com.priyanshu.tideline.update

import java.io.File
import java.security.MessageDigest

/** Reads the SHA256SUMS.txt that comes with a release, and hashes a downloaded file to compare with it. */
object Sha256Sums {
    private val line = Regex("""^([0-9a-fA-F]{64})\s+\*?(?:\./)?(.+?)\s*$""")

    /** The hash listed for [fileName] (`hash  name` or `hash *name`, as sha256sum and shasum print), lower case, or null. */
    fun find(text: String, fileName: String): String? =
        text.lineSequence().mapNotNull { line.matchEntire(it.trim()) }
            .firstOrNull { it.groupValues[2] == fileName }?.groupValues?.get(1)?.lowercase()

    fun hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
