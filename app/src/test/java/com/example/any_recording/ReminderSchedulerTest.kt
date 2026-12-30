package com.example.any_recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderSchedulerTest {
    private val now = 1_000_000_000L
    private val day = 24L * 60L * 60L * 1_000L

    @Test
    fun triggerAtMillis_calculatesEachSupportedOffset() {
        val dueAt = now + 31 * day

        assertEquals(dueAt, ReminderScheduler.triggerAtMillis(dueAt, 0, now))
        assertEquals(dueAt - 3 * day, ReminderScheduler.triggerAtMillis(dueAt, 3, now))
        assertEquals(dueAt - 7 * day, ReminderScheduler.triggerAtMillis(dueAt, 7, now))
        assertEquals(dueAt - 30 * day, ReminderScheduler.triggerAtMillis(dueAt, 30, now))
    }

    @Test
    fun triggerAtMillis_returnsNullForPastOrInvalidTriggers() {
        assertNull(ReminderScheduler.triggerAtMillis(now, 0, now))
        assertNull(ReminderScheduler.triggerAtMillis(now + 3 * day, 7, now))
        assertNull(ReminderScheduler.triggerAtMillis(now + day, 1, now))
        assertNull(ReminderScheduler.triggerAtMillis(null, 0, now))
    }

    @Test
    fun alarmIdentity_isStableForExplicitReminderBroadcast() {
        assertEquals("any-recording://reminder/42", ReminderScheduler.reminderDataString(42L))

        assertEquals(42L.hashCode(), ReminderScheduler.requestCodeFor(42L))
    }
}
