package com.rafyvitto.rsmaterialplus

import com.rafyvitto.rsmaterialplus.update.GitHubRelease
import com.rafyvitto.rsmaterialplus.update.GitHubUpdateMath
import com.rafyvitto.rsmaterialplus.update.ReleaseAsset
import com.rafyvitto.rsmaterialplus.update.UpdateStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdateCheckerTest {

    @Test
    fun versionComparison_handlesPrefixesMultiDigitSegmentsAndAlphaPrereleases() {
        assertTrue(GitHubUpdateMath.isUpdateAvailable("0.1.0-alpha", "v0.1.1-alpha"))
        assertTrue(GitHubUpdateMath.isUpdateAvailable("0.1.0-alpha", "v0.1.0"))
        assertTrue(GitHubUpdateMath.isUpdateAvailable("0.1.0-alpha.2", "v0.1.0-alpha.10"))
        assertTrue(GitHubUpdateMath.isUpdateAvailable("1.6.9", "v1.7.0"))
        assertTrue(GitHubUpdateMath.isUpdateAvailable("1.6.9", "v1.6.10"))
        assertTrue(GitHubUpdateMath.isUpdateAvailable("1.6", "v1.6.9"))
        assertTrue(GitHubUpdateMath.isUpdateAvailable("1.7.0-rc1", "v1.7.0"))

        assertFalse(GitHubUpdateMath.isUpdateAvailable("0.1.0-alpha", "v0.1.0-alpha"))
        assertFalse(GitHubUpdateMath.isUpdateAvailable("v0.1.0-alpha", "0.1.0-alpha"))
        assertFalse(GitHubUpdateMath.isUpdateAvailable("1.7", "v1.7.0"))
        assertFalse(GitHubUpdateMath.isUpdateAvailable("1.7.0", "v1.7.0-beta1"))
        assertFalse(GitHubUpdateMath.isUpdateAvailable("1.8.0", "v1.6.9"))
        assertFalse(GitHubUpdateMath.isUpdateAvailable("0.1.0-alpha", ""))
    }

    @Test
    fun updateUrls_pointAtRSMaterialPlusRepository() {
        assertEquals(
            "https://api.github.com/repos/rafyvitto/RSMaterialPlus/releases?per_page=15",
            GitHubUpdateMath.RELEASES_API_URL,
        )
        assertEquals(
            "https://github.com/rafyvitto/RSMaterialPlus/releases",
            GitHubUpdateMath.RELEASES_URL,
        )
    }

    @Test
    fun pickApk_prefersRSMaterialPlusApkAndRejectsInsecureUrls() {
        val assets = listOf(
            ReleaseAsset("checksums.txt", "https://example.com/checksums.txt", 128L),
            ReleaseAsset("RSMaterialPlus-insecure.apk", "http://example.com/bad.apk", 4_000_000L),
            ReleaseAsset("helper.apk", "https://example.com/helper.apk", 500_000L),
            ReleaseAsset("RSMaterialPlus-v0.1.1-alpha.apk", "https://example.com/RSMaterialPlus-v0.1.1-alpha.apk", 5_242_880L),
        )
        val picked = GitHubUpdateMath.pickApk(assets)
        assertEquals("RSMaterialPlus-v0.1.1-alpha.apk", picked?.name)
        assertEquals("5.0 MB", GitHubUpdateMath.formatSize(picked?.size))

        val fallback = GitHubUpdateMath.pickApk(
            listOf(
                ReleaseAsset("app-release.apk", "https://example.com/app-release.apk", 204_800L),
            ),
        )
        assertEquals("app-release.apk", fallback?.name)
        assertEquals("200 KB", GitHubUpdateMath.formatSize(fallback?.size))
    }

    @Test
    fun newestAndStatusFor_ignoreDraftsAndDetectAlphaUpdates() {
        val releases = listOf(
            sampleRelease("v0.1.0-alpha", isPrerelease = true),
            sampleRelease("v0.1.1-alpha", isPrerelease = true),
            sampleRelease("v0.2.0-alpha", isPrerelease = true, isDraft = true),
        )

        val newest = GitHubUpdateMath.newest(releases)
        assertEquals("v0.1.1-alpha", newest?.tagName)

        val available = GitHubUpdateMath.statusFor("0.1.0-alpha", releases)
        assertTrue(available is UpdateStatus.UpdateAvailable)
        assertEquals("v0.1.1-alpha", (available as UpdateStatus.UpdateAvailable).release.tagName)

        val upToDate = GitHubUpdateMath.statusFor("0.1.1-alpha", releases)
        assertTrue(upToDate is UpdateStatus.UpToDate)

        val empty = GitHubUpdateMath.statusFor("0.1.0-alpha", emptyList())
        assertTrue(empty is UpdateStatus.Error)
    }

    @Test
    fun downloadUrl_fallsBackToHttpsHtmlUrlAndRejectsInsecureUrls() {
        val noApk = sampleRelease("v0.1.1-alpha", apkUrl = null)
        assertEquals(
            "https://github.com/rafyvitto/RSMaterialPlus/releases/tag/v0.1.1-alpha",
            GitHubUpdateMath.downloadUrl(noApk),
        )

        val insecure = sampleRelease(
            tag = "v0.1.1-alpha",
            htmlUrl = "http://insecure.example.com/release",
            apkUrl = "javascript:alert(1)",
        )
        assertEquals(GitHubUpdateMath.RELEASES_URL, GitHubUpdateMath.downloadUrl(insecure))
        assertEquals("2026-12-29", GitHubUpdateMath.formatDate("2026-12-29T22:00:00Z"))
    }

    @Test
    fun autoCheckThrottle_respectsIntervalAndClockSkew() {
        val interval = GitHubUpdateMath.AUTO_CHECK_INTERVAL_MS
        assertTrue(GitHubUpdateMath.shouldAutoCheck(lastCheckedAtMs = 0L, nowMs = 1_000L))
        assertFalse(GitHubUpdateMath.shouldAutoCheck(lastCheckedAtMs = 10_000L, nowMs = 10_000L + interval - 1L))
        assertTrue(GitHubUpdateMath.shouldAutoCheck(lastCheckedAtMs = 10_000L, nowMs = 10_000L + interval))
        assertTrue(GitHubUpdateMath.shouldAutoCheck(lastCheckedAtMs = 50_000L, nowMs = 10_000L))
    }

    @Test
    fun updateDialogVisibility_respectsSkippedAndSessionDismissedVersions() {
        assertTrue(
            GitHubUpdateMath.shouldShowUpdateDialog(
                availableTag = "v0.1.1-alpha",
                skippedTag = null,
                sessionDismissedTag = null,
            ),
        )
        assertFalse(
            GitHubUpdateMath.shouldShowUpdateDialog(
                availableTag = "v0.1.1-alpha",
                skippedTag = "0.1.1-alpha",
                sessionDismissedTag = null,
            ),
        )
        assertFalse(
            GitHubUpdateMath.shouldShowUpdateDialog(
                availableTag = "v0.1.1-alpha",
                skippedTag = null,
                sessionDismissedTag = "V0.1.1-ALPHA",
            ),
        )
        // A newer release overrides a previously skipped older tag
        assertTrue(
            GitHubUpdateMath.shouldShowUpdateDialog(
                availableTag = "v0.1.2-alpha",
                skippedTag = "v0.1.1-alpha",
                sessionDismissedTag = "v0.1.1-alpha",
            ),
        )
        assertFalse(
            GitHubUpdateMath.shouldShowUpdateDialog(
                availableTag = "   ",
                skippedTag = null,
                sessionDismissedTag = null,
            ),
        )
    }

    @Test
    fun sanitizeApkFileName_andDownloadFraction_handleEdgeCases() {
        assertEquals(
            "RSMaterialPlus-v0.1.1-alpha.apk",
            GitHubUpdateMath.sanitizeApkFileName("RSMaterialPlus-v0.1.1-alpha.apk", "v0.1.1-alpha"),
        )
        assertEquals(
            "evil.apk",
            GitHubUpdateMath.sanitizeApkFileName("../../etc/evil.apk", "v0.1.1-alpha"),
        )
        assertEquals(
            "RSMaterialPlus-v0.1.1-alpha.apk",
            GitHubUpdateMath.sanitizeApkFileName(null, "v0.1.1-alpha"),
        )
        assertEquals(
            "custom_build.apk",
            GitHubUpdateMath.sanitizeApkFileName("custom build", "v0.1.1-alpha"),
        )

        assertNull(GitHubUpdateMath.downloadFraction(downloadedBytes = 1024L, totalBytes = -1L))
        assertNull(GitHubUpdateMath.downloadFraction(downloadedBytes = 1024L, totalBytes = 0L))
        assertEquals(0.5f, GitHubUpdateMath.downloadFraction(500L, 1000L)!!, 0.001f)
        assertEquals(1.0f, GitHubUpdateMath.downloadFraction(2000L, 1000L)!!, 0.001f)
    }

    @Test
    fun plainNotes_cleansUpMarkdownHeadingsBulletsAndLinks() {
        val cleaned = GitHubUpdateMath.plainNotes(
            """
            > [!NOTE]
            > ### What's New
            - **In-app updater** with `PackageInstaller` ([PR #1](https://github.com/rafyvitto/RSMaterialPlus))
            """.trimIndent(),
        )
        assertFalse(cleaned.contains("[!NOTE]"))
        assertTrue(cleaned.contains("What's New"))
        assertTrue(cleaned.contains("• In-app updater with PackageInstaller (PR #1)"))
    }

    private fun sampleRelease(
        tag: String,
        isPrerelease: Boolean = false,
        isDraft: Boolean = false,
        htmlUrl: String = "https://github.com/rafyvitto/RSMaterialPlus/releases/tag/$tag",
        apkUrl: String? = "https://github.com/rafyvitto/RSMaterialPlus/releases/download/$tag/RSMaterialPlus-$tag.apk",
    ) = GitHubRelease(
        tagName = tag,
        name = "RS Material+ $tag",
        body = "Release notes for $tag",
        htmlUrl = htmlUrl,
        publishedAt = "2026-12-29T22:00:00Z",
        isPrerelease = isPrerelease,
        isDraft = isDraft,
        apkUrl = apkUrl,
        apkSize = 4_413_341L,
        apkAssetName = "RSMaterialPlus-$tag.apk",
    )
}
