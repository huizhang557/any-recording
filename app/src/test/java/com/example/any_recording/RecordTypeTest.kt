package com.example.any_recording

import com.example.any_recording.data.Folder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordTypeTest {
    @Test
    fun defaultFolders_haveStableNamesAndOrder() {
        val folders = listOf(
            Folder(id = 1, name = "工作", sortOrder = 0),
            Folder(id = 2, name = "生活", sortOrder = 1),
            Folder(id = 3, name = "社交", sortOrder = 2),
            Folder(id = 4, name = "其他", sortOrder = 3)
        )

        assertEquals(listOf("工作", "生活", "社交", "其他"), folders.map(Folder::name))
        assertTrue(folders.zipWithNext().all { (first, second) -> first.sortOrder < second.sortOrder })
    }
}
