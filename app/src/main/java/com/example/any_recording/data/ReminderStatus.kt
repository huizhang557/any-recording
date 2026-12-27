package com.example.any_recording.data

enum class ReminderDueStatus { GREEN, YELLOW, RED }

private const val SIX_HOURS_MILLIS = 6L * 60L * 60L * 1_000L
private const val DAY_MILLIS = 24L * 60L * 60L * 1_000L

/** Returns null when a record has no active local due reminder. */
fun reminderDueStatus(record: Record, nowMillis: Long): ReminderDueStatus? {
    val dueAt = record.dueAt ?: return null
    if (!record.reminderEnabled || record.reminderCompleted || record.todoCompleted) return null
    if (dueAt - nowMillis <= SIX_HOURS_MILLIS) return ReminderDueStatus.RED
    val yellowAt = dueAt - record.reminderOffsetDays.coerceAtLeast(0) * DAY_MILLIS
    return if (nowMillis >= yellowAt) ReminderDueStatus.YELLOW else ReminderDueStatus.GREEN
}
