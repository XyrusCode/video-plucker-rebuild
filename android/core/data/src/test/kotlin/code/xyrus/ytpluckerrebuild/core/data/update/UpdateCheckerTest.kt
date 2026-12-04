package code.xyrus.ytpluckerrebuild.core.data.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
class UpdateCheckerTest {

    @Test
    fun parseLatestRelease_picksMatchingAbiAsset() {
        val json = releaseJson(
            tag = "v7.2.0",
            body = "Bug fixes",
            assets = listOf(
                asset("video-plucker-rebuild-arm64-v8a-release.apk", "https://example.com/arm64.apk"),
                asset("video-plucker-rebuild-x86_64-release.apk", "https://example.com/x64.apk"),
                asset("video-plucker-rebuild-universal-release.apk", "https://example.com/universal.apk"),
            ),
        )

        val info = UpdateChecker.parseLatestRelease(json, listOf("arm64-v8a", "armeabi-v7a"))

        assertNotNull(info)
        assertEquals("7.2.0", info.version)
        assertEquals("Bug fixes", info.releaseNotes)
        assertEquals("https://example.com/arm64.apk", info.downloadUrl)
        assertEquals("video-plucker-rebuild-arm64-v8a-release.apk", info.assetName)
    }

    @Test
    fun parseLatestRelease_fallsBackToUniversal() {
        val json = releaseJson(
            tag = "v7.2.0",
            body = "Notes",
            assets = listOf(
                asset("video-plucker-rebuild-universal-release.apk", "https://example.com/universal.apk"),
                asset("video-plucker-rebuild-x86-release.apk", "https://example.com/x86.apk"),
            ),
        )

        val info = UpdateChecker.parseLatestRelease(json, listOf("arm64-v8a"))

        assertNotNull(info)
        assertEquals("https://example.com/universal.apk", info.downloadUrl)
    }

    @Test
    fun parseLatestRelease_returnsNullWhenNoApkAssets() {
        val json = releaseJson(
            tag = "v7.2.0",
            body = "Notes",
            assets = listOf(
                asset("notes.txt", "https://example.com/notes.txt"),
            ),
        )

        val info = UpdateChecker.parseLatestRelease(json, listOf("arm64-v8a"))

        assertNull(info)
    }

    @Test
    fun parseLatestRelease_returnsNullWhenTagMissing() {
        val json = """{"tag_name":"","body":"Notes","html_url":"https://example.com","assets":[]}"""

        val info = UpdateChecker.parseLatestRelease(json, listOf("arm64-v8a"))

        assertNull(info)
    }

    @Test
    fun compareVersions_ordersNumericParts() {
        assertEquals(-1, UpdateChecker.compareVersions("7.1.0", "7.2.0"))
        assertEquals(1, UpdateChecker.compareVersions("8.0.0", "7.9.9"))
        assertEquals(0, UpdateChecker.compareVersions("7.2.0", "7.2.0"))
        assertEquals(0, UpdateChecker.compareVersions("v7.2.0", "7.2.0"))
    }

    @Test
    fun toAppRelease_mapsFields() {
        val info = UpdateApkInfo(
            version = "7.2.0",
            releaseNotes = "Hello",
            downloadUrl = "https://example.com/app.apk",
            assetName = "app.apk",
            htmlUrl = "https://github.com/example/release",
            publishedAt = 1234L,
        )

        val release = info.toAppRelease()

        assertEquals("7.2.0", release.version)
        assertEquals("https://github.com/example/release", release.url)
        assertEquals("Hello", release.notes)
        assertEquals(1234L, release.publishedAt)
    }

    private fun releaseJson(tag: String, body: String, assets: List<String>): String {
        val assetsJson = assets.joinToString(",")
        return """{"tag_name":"$tag","body":"$body",
            "html_url":"https://github.com/XyrusCode/video-plucker-rebuild/releases/tag/$tag",
            "published_at":"2026-12-04T00:00:00Z","assets":[$assetsJson]}"""
    }

    private fun asset(name: String, url: String): String {
        return """{"name":"$name","browser_download_url":"$url"}"""
    }
}
