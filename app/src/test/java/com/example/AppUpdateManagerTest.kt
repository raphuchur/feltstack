package com.example

import com.example.core.AppUpdateManager
import com.example.core.UpdatePreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun compareSemVer_detectsNewerEqualAndOlderVersions() {
        assertTrue(AppUpdateManager.compareSemVer("v1.3.0", "1.2.0") > 0)
        assertTrue(AppUpdateManager.compareSemVer("2.0.0", "1.9.9") > 0)
        assertTrue(AppUpdateManager.compareSemVer("1.2.1", "1.2.0") > 0)
        assertEquals(0, AppUpdateManager.compareSemVer("v1.2.0", "1.2.0"))
        assertTrue(AppUpdateManager.compareSemVer("1.1.9", "1.2.0") < 0)
    }

    @Test
    fun allowedGithubDownloadUrl_acceptsOnlyGithubHttpsHosts() {
        assertTrue(
            AppUpdateManager.isAllowedGithubDownloadUrl(
                "https://github.com/user/FeltStack/releases/download/v1.3.0/FeltStack-v1.3.0.apk"
            )
        )
        assertTrue(
            AppUpdateManager.isAllowedGithubDownloadUrl(
                "https://objects.githubusercontent.com/github-production-release-asset-123/app.apk"
            )
        )
        assertFalse(
            AppUpdateManager.isAllowedGithubDownloadUrl(
                "http://github.com/user/FeltStack/releases/download/v1.3.0/app.apk"
            )
        )
        assertFalse(
            AppUpdateManager.isAllowedGithubDownloadUrl(
                "https://evil.example.com/FeltStack.apk"
            )
        )
        assertFalse(
            AppUpdateManager.isAllowedGithubDownloadUrl(
                "https://127.0.0.1/FeltStack.apk"
            )
        )
    }

    @Test
    fun repoSlugNormalizationAndValidation_worksForUrlsAndSlugs() {
        assertEquals(
            "alice/FeltStack",
            UpdatePreferences.normalizeRepoSlug("https://github.com/alice/FeltStack/")
        )
        assertTrue(AppUpdateManager.isValidRepoSlug("alice/FeltStack"))
        assertFalse(AppUpdateManager.isValidRepoSlug("alice/FeltStack/extra"))
        assertFalse(AppUpdateManager.isValidRepoSlug("invalid slug"))
    }
}
