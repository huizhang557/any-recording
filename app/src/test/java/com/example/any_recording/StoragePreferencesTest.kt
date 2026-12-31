package com.example.any_recording

import android.content.Intent
import com.example.any_recording.data.DownloadAction
import com.example.any_recording.data.DownloadState
import com.example.any_recording.data.PublicDownloadStorage
import com.example.any_recording.data.PUBLIC_APK_RELATIVE_PATH
import com.example.any_recording.data.PUBLIC_BACKUP_RELATIVE_PATH
import com.example.any_recording.data.downloadActions
import com.example.any_recording.data.isSafeHttpsGitHubUrl
import com.example.any_recording.data.preferredDownloadUrl
import com.example.any_recording.data.publicDirectoryFallbackPath
import com.example.any_recording.data.safeDocumentFilename
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoragePreferencesTest {
    @Test fun filenamesAreSafeAndStable() {
        assertEquals("随手记-v1.7.0.apk", safeDocumentFilename("1.7.0"))
        assertFalse(safeDocumentFilename("../bad").contains('/'))
    }

    @Test fun downloadUrlUsesSafePriority() {
        val release = "https://github.com/huizhang557/any-recording/releases/tag/v1.7.0"
        val asset = "https://github.com/huizhang557/any-recording/releases/download/v1.7.0/app.apk"
        assertEquals(asset, preferredDownloadUrl(asset, release, release))
        assertEquals(release, preferredDownloadUrl("https://evil.example/a.apk", release, release))
        assertTrue(isSafeHttpsGitHubUrl(asset))
        assertFalse(isSafeHttpsGitHubUrl("http://github.com/huizhang557/any-recording/a"))
    }

    @Test fun mediaStorePathsAndFilenamesAreStable() {
        assertEquals("Download/anyrecording/backup/", PUBLIC_BACKUP_RELATIVE_PATH)
        assertEquals("Download/anyrecording/apk/", PUBLIC_APK_RELATIVE_PATH)
        assertEquals("app_release.apk", PublicDownloadStorage.safePublicFilename(" app release.apk "))
        assertEquals("download", PublicDownloadStorage.safePublicFilename("../"))
    }
    @Test fun fixedPublicPathsNeverExposeDocumentIds() {
        assertEquals("Download/anyrecording/backup", com.example.any_recording.data.PUBLIC_BACKUP_DISPLAY_PATH)
        assertEquals("Download/anyrecording/apk", com.example.any_recording.data.PUBLIC_APK_DISPLAY_PATH)
        assertFalse(com.example.any_recording.data.PUBLIC_APK_DISPLAY_PATH.contains("primary:"))
        assertFalse(com.example.any_recording.data.PUBLIC_APK_DISPLAY_PATH.contains("document"))
    }

    @Test fun directoryFallbackUsesStableLogicalPath() {
        assertEquals("Download/anyrecording/backup", publicDirectoryFallbackPath(PUBLIC_BACKUP_RELATIVE_PATH))
        assertEquals("Download/anyrecording/apk", publicDirectoryFallbackPath(PUBLIC_APK_RELATIVE_PATH))
    }

    @Test fun directoryOpeningUsesFileViewNotTreePicker() {
        assertEquals(Intent.ACTION_VIEW, PublicDownloadStorage.DIRECTORY_OPEN_ACTION)
        assertFalse(PublicDownloadStorage.DIRECTORY_OPEN_ACTION == Intent.ACTION_OPEN_DOCUMENT_TREE)
    }

    @Test fun emptyDirectoryFallbackRemainsStableAndDoesNotThrow() {
        assertEquals("Download/anyrecording/backup", publicDirectoryFallbackPath(PUBLIC_BACKUP_RELATIVE_PATH))
        assertEquals("Download/anyrecording/apk", publicDirectoryFallbackPath(PUBLIC_APK_RELATIVE_PATH))
    }
    @Test fun downloadSlotsFollowProductOrder() {
        assertEquals(listOf(DownloadAction.Cancel, DownloadAction.Pause, DownloadAction.Retry), downloadActions(DownloadState.Downloading(0, null, null, "1.0")))
        assertEquals(listOf(DownloadAction.Delete, DownloadAction.Install, DownloadAction.Retry), downloadActions(DownloadState.Completed(null, "1.0", false)))
    }
}
