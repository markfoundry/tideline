package com.priyanshu.tideline.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseInfoTest {
    private val page = "https://github.com/markfoundry/tideline/releases/tag/v0.2.0"

    private fun json(
        tag: String = "v0.2.0",
        draft: Boolean = false,
        prerelease: Boolean = false,
        assets: List<String> = listOf("Tideline-macOS-0.2.0.zip", "Tideline-0.2.0.apk", "SHA256SUMS.txt"),
        pageUrl: String = page,
    ): String {
        val base = "https://github.com/markfoundry/tideline/releases/download/$tag"
        val list = assets.joinToString(",") { """{"name":"$it","browser_download_url":"$base/$it","size":1}""" }
        return """{"tag_name":"$tag","html_url":"$pageUrl","draft":$draft,"prerelease":$prerelease,"body":"notes","assets":[$list]}"""
    }

    private fun status(current: String, body: String) = ReleaseInfo.parse(body)!!.status(SemVer.parse(current)!!)

    @Test
    fun newerReleaseWithAnApkIsAvailable() {
        val base = "https://github.com/markfoundry/tideline/releases/download/v0.2.0"
        assertEquals(
            UpdateStatus.Available("0.2.0", page, "$base/Tideline-0.2.0.apk", "Tideline-0.2.0.apk", "$base/SHA256SUMS.txt"),
            status("0.1.0", json()),
        )
    }

    @Test
    fun checksumsAreOptional() {
        val result = status("0.1.0", json(assets = listOf("Tideline-0.2.0.apk"))) as UpdateStatus.Available
        assertNull(result.checksumsUrl)
    }

    @Test
    fun releaseWithoutAnApkIsNotOffered() {
        assertEquals(UpdateStatus.UpToDate, status("0.1.0", json(assets = listOf("Tideline-macOS-0.2.0.zip", "SHA256SUMS.txt"))))
        assertEquals(UpdateStatus.UpToDate, status("0.1.0", json(assets = emptyList())))
        assertEquals(UpdateStatus.UpToDate, status("0.1.0", json(assets = listOf("Tideline-0.2.0.apk.sig", "other.apk"))))
    }

    @Test
    fun picksTheApkAmongOtherAssets() {
        val result = status("0.1.0", json(assets = listOf("SHA256SUMS.txt", "Tideline-macOS-0.2.0.zip", "Tideline-0.2.0.apk")))
        assertEquals("Tideline-0.2.0.apk", (result as UpdateStatus.Available).apkName)
    }

    @Test
    fun draftsAndPrereleasesAreIgnored() {
        assertEquals(UpdateStatus.UpToDate, status("0.1.0", json(draft = true)))
        assertEquals(UpdateStatus.UpToDate, status("0.1.0", json(prerelease = true)))
        assertEquals(UpdateStatus.UpToDate, status("0.1.0", json(tag = "v0.3.0-rc1")))
    }

    @Test
    fun sameOrOlderReleaseIsUpToDate() {
        assertEquals(UpdateStatus.UpToDate, status("0.2.0", json()))
        assertEquals(UpdateStatus.UpToDate, status("0.3.0", json()))
        assertEquals(UpdateStatus.UpToDate, status("v0.2.0", json()))
    }

    @Test
    fun versionOrderingUsesNumbers() {
        assertTrue(status("0.9.0", json(tag = "v0.10.0")) is UpdateStatus.Available)
        assertEquals(UpdateStatus.UpToDate, status("0.10.0", json(tag = "v0.9.0")))
    }

    @Test
    fun runningPrereleaseIsOfferedItsFinalRelease() {
        assertEquals("0.2.0", (status("0.2.0-rc1", json()) as UpdateStatus.Available).version)
    }

    @Test
    fun tagPrefixIsOptional() {
        assertTrue(status("0.1.0", json(tag = "0.2.0")) is UpdateStatus.Available)
    }

    @Test
    fun badDataIsUnknown() {
        assertNull(ReleaseInfo.parse("not json"))
        assertNull(ReleaseInfo.parse("""{"message":"Not Found"}"""))
        assertNull(ReleaseInfo.parse("[]"))
        assertEquals(UpdateStatus.Unknown, status("0.1.0", json(tag = "nightly")))
        assertEquals(UpdateStatus.Unknown, status("0.1.0", json(pageUrl = "http://example.com/plain")))
    }
}
