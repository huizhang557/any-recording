package com.example.any_recording

import com.example.any_recording.data.DueFilter
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordFilter
import com.example.any_recording.data.RecordSort
import com.example.any_recording.data.RecordType
import com.example.any_recording.data.matches
import com.example.any_recording.data.reminderTriggerAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordFilterTest {
    private val now = 1_700_000_000_000L
    @Test fun filtersAndSortsByTitle() {
        val records = listOf(Record(1, RecordType.NOTE.id, "Zoo"), Record(2, RecordType.NOTE.id, "Alpha", pinned = true))
        val result = RecordFilter(sort = RecordSort.TITLE).apply(records, now)
        assertEquals(listOf(2L, 1L), result.map { it.id })
    }
    @Test fun overdueFilterUsesDueDate() {
        val record = Record(1, RecordType.NOTE.id, "A", dueAt = now - 1)
        assertTrue(DueFilter.OVERDUE.matches(record.dueAt, now))
    }
    @Test fun reminderOffsetIsAppliedAndPastDueIsImmediate() {
        val due = now + 8 * 86_400_000L
        assertEquals(due - 3 * 86_400_000L, reminderTriggerAt(due, 3, now))
        assertTrue(reminderTriggerAt(now - 1, 7, now) > now)
    }
}
