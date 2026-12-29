package com.example.any_recording

import com.example.any_recording.data.Folder
import com.example.any_recording.data.RecordFilter
import com.example.any_recording.ui.home.folderFilterEntries
import com.example.any_recording.ui.home.folderFilterIndex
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

    @Test fun nextIndexWrapsBothDirections() {
        assertEquals(3, nextFolderFilterIndex(0, -1, 4))
        assertEquals(0, nextFolderFilterIndex(3, 1, 4))
    }
}
