package com.priyanshu.tideline.update

import org.json.JSONObject

/** What the update check found. [Unknown] covers every failure (offline, rate limit, bad data). */
sealed interface UpdateStatus {
    data object UpToDate : UpdateStatus
    data object Unknown : UpdateStatus

    /** [checksumsUrl] is the release's SHA256SUMS.txt, when it has one. */
    data class Available(
        val version: String,
        val notesUrl: String,
        val apkUrl: String,
        val apkName: String,
        val checksumsUrl: String?,
    ) : UpdateStatus
}

data class ReleaseAsset(val name: String, val url: String)

/** The part of GitHub's release JSON the check uses. */
data class ReleaseInfo(
    val tag: String,
    val pageUrl: String,
    val draft: Boolean,
    val prerelease: Boolean,
    val assets: List<ReleaseAsset>,
) {
    /**
     * Decides what this release means for the version that is running. Drafts and prereleases are ignored, and a
     * newer release without an APK is not offered, so both read as up to date.
     */
    fun status(current: SemVer): UpdateStatus {
        if (draft || prerelease) return UpdateStatus.UpToDate
        val latest = SemVer.parse(tag) ?: return UpdateStatus.Unknown
        if (latest.isPrerelease || latest <= current) return UpdateStatus.UpToDate
        val apk = assets.firstOrNull { isUpdateApk(it.name) } ?: return UpdateStatus.UpToDate
        val sums = assets.firstOrNull { it.name == CHECKSUMS_NAME }
        val links = listOfNotNull(pageUrl, apk.url, sums?.url)
        if (links.any { !it.startsWith("https://") }) return UpdateStatus.Unknown
        return UpdateStatus.Available(latest.toString(), pageUrl, apk.url, apk.name, sums?.url)
    }

    companion object {
        const val CHECKSUMS_NAME = "SHA256SUMS.txt"

        /**
         * The release asset this app updates from: `TidelineAndroid-<version>.apk`.
         *
         * Up to v0.2.0 the app id was com.priyanshu.tideline and the asset was `Tideline-<version>.apk`; that
         * updater offers any asset that starts with "Tideline-" and ends with ".apk". The new app id is a different
         * app to Android, so an old install that downloaded the new APK would end up with two Tidelines. The new
         * name deliberately does not start with "Tideline-": old installs find no APK, stay on 0.2.0 and are
         * uninstalled by hand. Do not rename the asset back. See docs/RELEASING.md.
         */
        const val APK_PREFIX = "TidelineAndroid-"

        fun isUpdateApk(name: String): Boolean = name.startsWith(APK_PREFIX) && name.endsWith(".apk")

        fun parse(text: String): ReleaseInfo? = runCatching {
            val root = JSONObject(text)
            val list = root.optJSONArray("assets")
            val assets = if (list == null) emptyList() else (0 until list.length()).map {
                val item = list.getJSONObject(it)
                ReleaseAsset(item.getString("name"), item.getString("browser_download_url"))
            }
            ReleaseInfo(root.getString("tag_name"), root.getString("html_url"), root.optBoolean("draft"), root.optBoolean("prerelease"), assets)
        }.getOrNull()
    }
}
