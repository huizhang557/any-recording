package com.example.any_recording

import com.example.any_recording.data.VersionCheckState
import com.example.any_recording.data.VersionRelease
import com.example.any_recording.data.isSafeGitHubReleaseUrl
import com.example.any_recording.data.normalizeVersionTag
import com.example.any_recording.data.parseLatestReleaseJson
import com.example.any_recording.data.stateForRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionUpdateTest {
    @Test fun normalizesTagsAndComparesNumericSegments() {
        assertEquals("1.6.0", normalizeVersionTag("v1.6.0"))
        assertEquals("1.6.0", normalizeVersionTag("1.6.0"))
        assertTrue(normalizeVersionTag("1.10.0") != normalizeVersionTag("1.9.0"))
        assertEquals(null, normalizeVersionTag("release-latest"))
    }

    @Test fun parsesLatestReleaseFieldsAndRejectsUnsafeUrl() {
        val release = parseLatestReleaseJson("""{"tag_name":"v1.7.0","name":"更新","body":"修复问题","html_url":"https://github.com/huizhang557/any-recording/releases/tag/v1.7.0","published_at":"2026-01-01T00:00:00Z"}""")
        assertEquals("1.7.0", release.latestVersion)
        assertEquals("更新", release.title)
        assertEquals("https://github.com/huizhang557/any-recording/releases/tag/v1.7.0", release.htmlUrl)
        assertTrue(isSafeGitHubReleaseUrl("https://github.com/huizhang557/any-recording/releases/tag/v1.7.0"))
        assertTrue(!isSafeGitHubReleaseUrl("https://evil.example/releases/v1.7.0"))
        assertTrue(!isSafeGitHubReleaseUrl("http://github.com/huizhang557/any-recording/releases/tag/v1.7.0"))
    }

    @Test fun stateDistinguishesAvailableUpToDateAndInvalid() {
        val release = VersionRelease("1.10.0", "title", "body", null, null)
        assertTrue(stateForRelease("1.9.0", release) is VersionCheckState.Available)
        assertTrue(stateForRelease("1.10.0", release) is VersionCheckState.UpToDate)
        assertTrue(stateForRelease("bad", release) is VersionCheckState.Failed)
    }
}
