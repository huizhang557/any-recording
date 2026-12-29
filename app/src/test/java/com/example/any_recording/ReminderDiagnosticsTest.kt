package com.example.any_recording

import com.example.any_recording.data.Record
import com.example.any_recording.data.ReminderAlertMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderDiagnosticsTest {
    private val now = 1_000_000_000L
    private val day = 24L * 60L * 60L * 1_000L

    @Test
    fun alertModes_haveStableDistinctChannels() {
        assertEquals(3, ReminderAlertMode.entries.map { it.channelId }.distinct().size)
        assertEquals(ReminderAlertMode.DEFAULT, ReminderAlertMode.fromStorage("unknown"))
        assertEquals(ReminderAlertMode.RING, ReminderAlertMode.fromStorage("ring"))
    }

    @Test
    fun diagnostics_countsOnlyFutureActiveTriggers() {
        val valid = Record(id = 1, dueAt = now + 7 * day, reminderEnabled = true, reminderOffsetDays = 3)
        val complete = valid.copy(id = 2, reminderCompleted = true)
        val past = valid.copy(id = 3, dueAt = now + day)

        val diagnostic = ReminderDiagnostics.create(
            records = listOf(valid, complete, past), nowMillis = now,
            notificationPermissionGranted = true, notificationsEnabled = true,
            channelExists = true, channelBlocked = false, channelImportance = 3,
            canScheduleExactAlarms = false
        )

        assertEquals(1, diagnostic.activeReminderCount)
        assertEquals(now + 4 * day, diagnostic.nextTriggerAtMillis)
        assertEquals(ReminderDiagnosticLevel.WARNING, ReminderDiagnostics.alarmStatus(diagnostic).level)
    }

    @Test
    fun noFutureReminder_hasNoNextTrigger() {
        val diagnostic = ReminderDiagnostics.create(emptyList(), now, true, true, false, false, 0, true)
        assertNull(diagnostic.nextTriggerAtMillis)
        assertEquals(ReminderDiagnosticLevel.WARNING, ReminderDiagnostics.channelStatus(diagnostic, ReminderAlertMode.DEFAULT).level)
    }
}
