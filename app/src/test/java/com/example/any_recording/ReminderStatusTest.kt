package com.example.any_recording

import com.example.any_recording.data.Record
import com.example.any_recording.data.ReminderDueStatus
import com.example.any_recording.data.reminderDueStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderStatusTest {
    private val now = 1_700_000_000_000L
    private fun record(dueAt: Long, offset: Int = 3) = Record(dueAt = dueAt, reminderEnabled = true, reminderOffsetDays = offset)

    @Test fun beforeReminderWindow_isGreen() = assertEquals(ReminderDueStatus.GREEN, reminderDueStatus(record(now + 5 * DAY), now))
    @Test fun insideReminderWindow_isYellow() = assertEquals(ReminderDueStatus.YELLOW, reminderDueStatus(record(now + 2 * DAY), now))
    @Test fun exactlySixHours_isRed() = assertEquals(ReminderDueStatus.RED, reminderDueStatus(record(now + 6 * HOUR), now))
    @Test fun overdue_isRed() = assertEquals(ReminderDueStatus.RED, reminderDueStatus(record(now - 1), now))

    private companion object { const val HOUR = 3_600_000L; const val DAY = 24 * HOUR }
}
