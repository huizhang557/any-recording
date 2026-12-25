package com.example.any_recording

import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordFilter
import com.example.any_recording.data.RecordSort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordFilterTest {
    @Test fun excludesTodosAndSortsPinnedTitle() {
        val records = listOf(Record(id = 1, title = "Zoo"), Record(id = 2, title = "Alpha", pinned = true), Record(id = 3, title = "Todo", isTodo = true))
        val result = RecordFilter(sort = RecordSort.TITLE).apply(records)
        assertEquals(listOf(2L, 1L), result.map { it.id })
    }
    @Test fun filtersUncategorizedRecords() {
        val records = listOf(Record(id = 1, title = "A"), Record(id = 2, title = "B", folderId = 5))
        assertTrue(RecordFilter(uncategorizedOnly = true).apply(records).all { it.folderId == null })
    }

    @Test fun defaultSortShowsMostRecentlyUpdatedRecordFirst() {
        val records = listOf(
            Record(id = 1, title = "Older", updatedAt = 100L),
            Record(id = 2, title = "Newer", updatedAt = 200L)
        )

        assertEquals(listOf(2L, 1L), RecordFilter().apply(records).map { it.id })
    }
}
