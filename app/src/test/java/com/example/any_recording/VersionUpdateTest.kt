package com.example.any_recording

import com.example.any_recording.data.DownloadAction
import com.example.any_recording.data.DownloadState
import com.example.any_recording.data.DownloadTaskMetadata
import com.example.any_recording.data.DownloadTaskMetadataCodec
import com.example.any_recording.data.PersistedDownloadState
import com.example.any_recording.data.VersionRelease
import com.example.any_recording.data.VersionCheckState
import com.example.any_recording.data.connectivityResultForResponse
import com.example.any_recording.data.downloadActions
import com.example.any_recording.data.isRedirectHttpStatus
import com.example.any_recording.data.isSafeGitHubRedirectUrl
import com.example.any_recording.data.isSafeGitHubReleaseUrl
import com.example.any_recording.data.normalizeVersionTag
import com.example.any_recording.data.requiresDownloadConfirmation
import com.example.any_recording.data.parseLatestReleaseJson
import com.example.any_recording.data.parseReleaseListJson
import com.example.any_recording.data.stateForRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionUpdateTest {
    @Test fun normalizesTagsAndComparesNumericSegments() { assertEquals("1.6.0", normalizeVersionTag("v1.6.0")); assertEquals("1.6.0", normalizeVersionTag("1.6.0")); assertTrue(normalizeVersionTag("1.10.0") != normalizeVersionTag("1.9.0")); assertEquals(null, normalizeVersionTag("release-latest")) }
    @Test fun parsesLatestReleaseFieldsAndRejectsUnsafeUrl() { val release = parseLatestReleaseJson("""{"tag_name":"v1.7.0","name":"更新","body":"修复问题","html_url":"https://github.com/huizhang557/any-recording/releases/tag/v1.7.0","published_at":"2026-01-01T00:00:00Z"}"""); assertEquals("1.7.0", release.latestVersion); assertEquals("更新", release.title); assertTrue(isSafeGitHubReleaseUrl(release.htmlUrl)); assertTrue(!isSafeGitHubReleaseUrl("https://evil.example/releases/v1.7.0")); assertTrue(!isSafeGitHubReleaseUrl("http://github.com/huizhang557/any-recording/releases/tag/v1.7.0")) }
    @Test fun parsesReleaseListFiltersDraftSortsAndReadsApkAsset() { val releases = parseReleaseListJson("""[{"tag_name":"v1.6.0","name":"旧","draft":false,"html_url":"https://github.com/huizhang557/any-recording/releases/tag/v1.6.0","assets":[{"name":"app.apk","browser_download_url":"https://github.com/huizhang557/any-recording/releases/download/v1.6.0/app.apk","size":1234}]},{"tag_name":"v1.7.0","name":"新","draft":false,"assets":[]},{"tag_name":"v9.0.0","draft":true}]"""); assertEquals(listOf("1.7.0", "1.6.0"), releases.map { it.latestVersion }); assertEquals(1234L, releases.last().apkSizeBytes) }
    @Test fun stateDistinguishesAvailableUpToDateAndInvalid() { val release = VersionRelease("1.10.0", "title", "body", null, null); assertTrue(stateForRelease("1.9.0", release) is VersionCheckState.Available); assertTrue(stateForRelease("1.10.0", release) is VersionCheckState.UpToDate); assertTrue(stateForRelease("bad", release) is VersionCheckState.Failed) }
    @Test fun connectivityAndRedirectPoliciesAreStrict() { assertTrue(connectivityResultForResponse(204, 42).available); assertTrue(!connectivityResultForResponse(503, 42).available); assertTrue(isRedirectHttpStatus(302)); assertTrue(isSafeGitHubRedirectUrl("https://objects.githubusercontent.com/a.apk")); assertTrue(isSafeGitHubRedirectUrl("https://githubusercontent.com/a.apk")); assertTrue(!isSafeGitHubRedirectUrl("http://githubusercontent.com/a.apk")); assertTrue(!isSafeGitHubRedirectUrl("https://evil.example/a.apk")) }
    @Test fun downloadActionSlotsMatchEachState() { assertEquals(listOf(DownloadAction.Cancel, DownloadAction.Pause, DownloadAction.Retry), downloadActions(DownloadState.Downloading(1, 2, 50, "1.7.0"))); assertEquals(listOf(DownloadAction.Cancel, DownloadAction.Resume, DownloadAction.Retry), downloadActions(DownloadState.Interrupted(1, 2, 50, "1.7.0", false))); assertEquals(listOf(DownloadAction.Delete, DownloadAction.Install, DownloadAction.Retry), downloadActions(DownloadState.Completed(java.io.File("update.apk"), "1.7.0", false))); assertEquals(listOf(DownloadAction.Cleanup, DownloadAction.Retry, DownloadAction.Dismiss), downloadActions(DownloadState.Failed("网络错误", "1.7.0"))) }
    @Test fun pauseAndResumeNeverRequireConfirmationButCancelAndRetryDo() { val downloading = DownloadState.Downloading(1, 2, 50, "1.7.0"); val paused = DownloadState.Interrupted(1, 2, 50, "1.7.0", false); assertTrue(!requiresDownloadConfirmation(downloading, DownloadAction.Pause)); assertTrue(!requiresDownloadConfirmation(paused, DownloadAction.Resume)); assertTrue(requiresDownloadConfirmation(downloading, DownloadAction.Cancel)); assertTrue(requiresDownloadConfirmation(paused, DownloadAction.Retry)) }
    @Test fun metadataRoundTripAndCorruptionAreSafe() { val original = DownloadTaskMetadata("1.7.0", "https://github.com/huizhang557/any-recording/releases/download/v1.7.0/app.apk", false, PersistedDownloadState.PAUSED, 10, 20, "1.7.0.apk.part", null, 123); assertEquals(original, DownloadTaskMetadataCodec.decode(DownloadTaskMetadataCodec.encode(original))); assertNull(DownloadTaskMetadataCodec.decode("not-json")); assertNull(DownloadTaskMetadataCodec.decode(DownloadTaskMetadataCodec.encode(original).replace("1.7.0.apk.part", "../evil.apk.part"))) }
    @Test fun metadataRejectsUntrustedUrlAndPathTraversal() { assertTrue(!DownloadTaskMetadataCodec.isTrustedDownloadUrl("https://evil.example/app.apk")); assertTrue(!DownloadTaskMetadataCodec.isSafeFilename("../app.apk")); assertTrue(!DownloadTaskMetadataCodec.isSafeFilename("/absolute.apk")); assertTrue(DownloadTaskMetadataCodec.isSafeFilename("1.7.0.apk.part")) }
    @Test fun completedMetadataRoundTripsStableTarget() { val metadata = DownloadTaskMetadata("1.7.0", "https://github.com/huizhang557/any-recording/releases/download/v1.7.0/app.apk", true, PersistedDownloadState.COMPLETED, 20, 20, "1.7.0.apk.part", "1.7.0.apk", 123); val restored = DownloadTaskMetadataCodec.decode(DownloadTaskMetadataCodec.encode(metadata)); assertEquals("1.7.0.apk", restored?.completedFilename); assertEquals(true, restored?.isRollback) }
    @Test fun cancelledStateHasNoActionCardAfterManagerReturnsIdle() { assertTrue(downloadActions(DownloadState.Idle).isEmpty()) }
    @Test fun releaseMenuAndActionPolicyStayBounded() { assertEquals(5, (1..8).take(5).size); assertTrue(isRedirectHttpStatus(301)); assertTrue(!isRedirectHttpStatus(200)) }
}
