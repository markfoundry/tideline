package com.priyanshu.tideline.update

import java.io.File

/** Whether the update can be checked before it is installed. There is no "skip the check" outcome. */
sealed interface Checksum {
    /** The SHA-256 the release lists for the APK, lower case. */
    data class Known(val sha256: String) : Checksum

    /** The check cannot be done, so the update must not be installed. [message] says why, for the banner. */
    data class Unavailable(val message: String) : Checksum
}

/**
 * The SHA-256 check is mandatory: the hash must be known before anything is downloaded, and the downloaded file
 * must match it. A release without a checksum file, a checksum file that cannot be fetched, or one that does not
 * list the APK all end the update with a message instead of installing an unchecked file.
 */
object UpdateVerifier {
    const val NO_CHECKSUMS = "This release has no checksum file, so the update cannot be verified and was not installed."
    const val FETCH_FAILED = "The checksum file could not be fetched, so the update cannot be verified and was not installed."
    const val NOT_LISTED = "The checksum file does not list this update, so it cannot be verified and was not installed."
    const val MISMATCH = "The download did not match its checksum, so it was not installed."

    /** [fetchText] downloads a small text file and throws when it cannot. */
    fun expected(checksumsUrl: String?, apkName: String, fetchText: (url: String) -> String): Checksum {
        if (checksumsUrl.isNullOrBlank()) return Checksum.Unavailable(NO_CHECKSUMS)
        val text = runCatching { fetchText(checksumsUrl) }.getOrElse { return Checksum.Unavailable(FETCH_FAILED) }
        val hash = Sha256Sums.find(text, apkName) ?: return Checksum.Unavailable(NOT_LISTED)
        return Checksum.Known(hash)
    }

    /** True when [file] has the expected hash. A file that does not match (or cannot be read) is deleted. */
    fun accept(file: File, expected: Checksum.Known): Boolean {
        val matches = runCatching { Sha256Sums.hex(file).equals(expected.sha256, ignoreCase = true) }.getOrDefault(false)
        if (!matches) file.delete()
        return matches
    }
}
