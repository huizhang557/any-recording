package com.example.any_recording

import com.example.any_recording.data.Folder
import com.example.any_recording.data.FolderSwipeDirection
import com.example.any_recording.data.RecordFilter
import com.example.any_recording.ui.home.folderFilterEntries
import com.example.any_recording.ui.home.folderFilterIndex
import com.example.any_recording.ui.home.folderNavigationDelta
import com.example.any_recording.ui.home.folderSwipeDelta
import com.example.any_recording.ui.home.nextFolderFilterIndex
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderFilterNavigationTest {
    private val folders = listOf(Folder(id = 10L, name = "工作"), Folder(id = 20L, name = "生活"))

    @Test fun entriesKeepAllUncategorizedThenFoldersOrder() {
        assertEquals(listOf(null, Long.MIN_VALUE, 10L, 20L), folderFilterEntries(folders))
    }

    @Test fun indexMapsUncategorizedAndFolder() {
        assertEquals(1, folderFilterIndex(RecordFilter(uncategorizedOnly = true), folders))
        assertEquals(2, folderFilterIndex(RecordFilter(folderId = 10L), folders))
    }

    @Test fun swipeDirectionUsesLeftAsPreviousAndRightAsNext() {
        assertEquals(0, nextFolderFilterIndex(0, -1, folderFilterEntries(folders).size))
        assertEquals(1, nextFolderFilterIndex(0, 1, folderFilterEntries(folders).size))
        assertEquals(3, nextFolderFilterIndex(3, 1, folderFilterEntries(folders).size))
        assertEquals(0, nextFolderFilterIndex(1, -1, folderFilterEntries(folders).size))
    }

    @Test fun swipeDirectionMappingSupportsBothSettings() {
        assertEquals(1, folderNavigationDelta(-1, FolderSwipeDirection.LEFT_TO_NEXT))
        assertEquals(-1, folderNavigationDelta(1, FolderSwipeDirection.LEFT_TO_NEXT))
        assertEquals(-1, folderNavigationDelta(-1, FolderSwipeDirection.LEFT_TO_PREVIOUS))
        assertEquals(1, folderNavigationDelta(1, FolderSwipeDirection.LEFT_TO_PREVIOUS))
    }

    @Test fun defaultSwipeDirectionIsLeftToNext() {
        assertEquals(FolderSwipeDirection.LEFT_TO_NEXT, FolderSwipeDirection.fromStorage(null))
        assertEquals(FolderSwipeDirection.LEFT_TO_NEXT, FolderSwipeDirection.fromStorage("unknown"))
        assertEquals(FolderSwipeDirection.LEFT_TO_PREVIOUS, FolderSwipeDirection.fromStorage(FolderSwipeDirection.LEFT_TO_PREVIOUS.name))
        assertEquals(FolderSwipeDirection.LEFT_TO_NEXT, FolderSwipeDirection.fromStorage(FolderSwipeDirection.LEFT_TO_NEXT.name))
    }

    @Test fun oneCompletedGestureEmitsAtMostOneDelta() {
        assertEquals(-1, folderSwipeDelta(-96f, 12f))
        assertEquals(1, folderSwipeDelta(96f, 12f))
        assertEquals(null, folderSwipeDelta(96f, 100f))
        assertEquals(null, folderSwipeDelta(40f, 0f))
    }

    @Test fun verticalGestureDoesNotEmitFolderDelta() {
        assertEquals(null, folderSwipeDelta(12f, 96f))
        assertEquals(null, folderSwipeDelta(-12f, -96f))
    }

    @Test fun horizontalGestureUsesOneDeltaAfterThreshold() {
        assertEquals(-1, folderSwipeDelta(-65f, 10f))
        assertEquals(1, folderSwipeDelta(65f, -10f))
        assertEquals(null, folderSwipeDelta(63f, 0f))
    }
}
