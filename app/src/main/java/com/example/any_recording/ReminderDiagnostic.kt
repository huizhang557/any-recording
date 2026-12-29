package com.example.any_recording

import com.example.any_recording.data.Record
import com.example.any_recording.data.ReminderAlertMode

/** A display-ready diagnostic snapshot. It contains no Android framework dependencies and is unit-testable. */
data class ReminderDiagnostic(
    val notificationPermissionGranted: Boolean,
    val notificationsEnabled: Boolean,
    val channelExists: Boolean,
    val channelBlocked: Boolean,
    val channelImportance: Int,
    val canScheduleExactAlarms: Boolean,
    val activeReminderCount: Int,
    val nextTriggerAtMillis: Long?
)

enum class ReminderDiagnosticLevel { GOOD, WARNING, ERROR }

data class ReminderDiagnosticStatus(val level: ReminderDiagnosticLevel, val text: String)

object ReminderDiagnostics {
    fun activeReminders(records: List<Record>, nowMillis: Long): List<Pair<Record, Long>> = records.mapNotNull { record ->
        ReminderScheduler.triggerAtMillis(record.dueAt, record.reminderOffsetDays, nowMillis)
            ?.takeIf { record.reminderEnabled && !record.reminderCompleted && !record.todoCompleted }
            ?.let { record to it }
    }

    fun create(
        records: List<Record>,
        nowMillis: Long,
        notificationPermissionGranted: Boolean,
        notificationsEnabled: Boolean,
        channelExists: Boolean,
        channelBlocked: Boolean,
        channelImportance: Int,
        canScheduleExactAlarms: Boolean
    ): ReminderDiagnostic {
        val active = activeReminders(records, nowMillis)
        return ReminderDiagnostic(
            notificationPermissionGranted = notificationPermissionGranted,
            notificationsEnabled = notificationsEnabled,
            channelExists = channelExists,
            channelBlocked = channelBlocked,
            channelImportance = channelImportance,
            canScheduleExactAlarms = canScheduleExactAlarms,
            activeReminderCount = active.size,
            nextTriggerAtMillis = active.minOfOrNull { it.second }
        )
    }

    fun notificationPermissionStatus(diagnostic: ReminderDiagnostic): ReminderDiagnosticStatus = when {
        !diagnostic.notificationPermissionGranted -> ReminderDiagnosticStatus(ReminderDiagnosticLevel.ERROR, "通知权限未允许：提醒不会显示")
        !diagnostic.notificationsEnabled -> ReminderDiagnosticStatus(ReminderDiagnosticLevel.ERROR, "应用通知已在系统中关闭")
        else -> ReminderDiagnosticStatus(ReminderDiagnosticLevel.GOOD, "通知权限已允许")
    }

    fun channelStatus(diagnostic: ReminderDiagnostic, mode: ReminderAlertMode): ReminderDiagnosticStatus = when {
        !diagnostic.channelExists -> ReminderDiagnosticStatus(ReminderDiagnosticLevel.WARNING, "通知渠道将在下次安排或发送提醒时创建")
        diagnostic.channelBlocked || diagnostic.channelImportance == 0 -> ReminderDiagnosticStatus(ReminderDiagnosticLevel.ERROR, "${mode.channelName}已被系统关闭")
        else -> ReminderDiagnosticStatus(ReminderDiagnosticLevel.GOOD, "${mode.channelName}可用")
    }

    fun alarmStatus(diagnostic: ReminderDiagnostic): ReminderDiagnosticStatus =
        if (diagnostic.canScheduleExactAlarms) {
            ReminderDiagnosticStatus(ReminderDiagnosticLevel.GOOD, "精确闹钟权限可用；新提醒使用精确闹钟，系统 Doze/厂商策略仍可能影响实际送达")
        } else {
            ReminderDiagnosticStatus(ReminderDiagnosticLevel.WARNING, "精确闹钟权限不可用；使用非精确兼容回退，系统或厂商省电策略可能延后提醒")
        }
}
