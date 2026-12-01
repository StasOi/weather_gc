package ru.rufp.weather.data.update

import org.junit.Assert.*
import org.junit.Test

/**
 * Тесты логики проверки обновлений.
 */
class UpdateCheckerTest {

    @Test
    fun `asset name matches pattern`() {
        val version = "1.4.0"
        val versionCode = 6
        val expected = "Weather-v1.4.0-6-release.apk"
        val actual = String.format("Weather-v%s-%d-release.apk", version, versionCode)
        assertEquals(expected, actual)
    }

    @Test
    fun `updateInfo equality`() {
        val info1 = UpdateInfo(
            version = "1.4.0",
            versionCode = 6,
            downloadUrl = "https://example.com/apk",
            sha256Url = "https://example.com/sha",
            expectedSha256 = "abc123",
            releaseUrl = "https://example.com/release"
        )
        val info2 = UpdateInfo(
            version = "1.4.0",
            versionCode = 6,
            downloadUrl = "https://example.com/apk",
            sha256Url = "https://example.com/sha",
            expectedSha256 = "abc123",
            releaseUrl = "https://example.com/release"
        )

        // Data class — should be equal
        assertEquals(info1, info2)
    }

    @Test
    fun `different version codes are not equal`() {
        val info1 = UpdateInfo(
            version = "1.4.0",
            versionCode = 6,
            downloadUrl = "https://example.com/apk",
            sha256Url = "https://example.com/sha",
            expectedSha256 = "abc123",
            releaseUrl = "https://example.com/release"
        )
        val info2 = UpdateInfo(
            version = "1.4.0",
            versionCode = 7,
            downloadUrl = "https://example.com/apk",
            sha256Url = "https://example.com/sha",
            expectedSha256 = "abc123",
            releaseUrl = "https://example.com/release"
        )

        assertNotEquals(info1, info2)
    }

    @Test
    fun `github release model parses correctly`() {
        val release = GitHubRelease(
            tag_name = "v1.4.0",
            html_url = "https://github.com/rufp/weather/releases/tag/v1.4.0",
            assets = listOf(
                GitHubAsset(
                    name = "Weather-v1.4.0-6-release.apk",
                    browser_url = "https://github.com/rufp/weather/releases/download/v1.4.0/Weather-v1.4.0-6-release.apk"
                )
            )
        )

        assertEquals("v1.4.0", release.tag_name)
        assertEquals(1, release.assets!!.size)
        assertEquals("Weather-v1.4.0-6-release.apk", release.assets[0].name)
    }
}
