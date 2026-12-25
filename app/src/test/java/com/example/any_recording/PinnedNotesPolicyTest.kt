package com.example.any_recording

import com.example.any_recording.data.PinnedNotesPolicy
import com.example.any_recording.data.Record
import org.junit.Assert.assertEquals
import org.junit.Test

class PinnedNotesPolicyTest {
    @Test
    fun returnsOldestPinnedRecordByUpdateTime() {
        val records = listOf(
            Record(id = 1, pinned = true, updatedAt = 300),
            Record(id = 2, pinned = true, updatedAt = 100),
            Record(id = 3, pinned = false, updatedAt = 1),
            Record(id = 4, pinned = true, updatedAt = 200)
        )
        assertEquals(2L, PinnedNotesPolicy.oldestPinnedRecordId(records))
    }

    @Test
    fun breaksEqualUpdateTimeByRecordId() {
        val records = listOf(
            Record(id = 8, pinned = true, updatedAt = 100),
            Record(id = 4, pinned = true, updatedAt = 100)
        )
        assertEquals(4L, PinnedNotesPolicy.oldestPinnedRecordId(records))
    }
}
