package com.example.any_recording

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.any_recording.data.Record
import com.example.any_recording.data.ReminderAlertMode

/** Reads Android state and delegates the status calculation to the pure [ReminderDiagnostics] functions. */
fun createReminderDiagnostic(
    context: Context,
    records: List<Record>,
    mode: ReminderAlertMode,
    nowMillis: Long
): ReminderDiagnostic {
    val notificationManager = context.getSystemService(NotificationManager::class.java)
    val channel = notificationManager.getNotificationChannel(mode.channelId)
    val alarmManager = context.getSystemService(AlarmManager::class.java)
    return ReminderDiagnostics.create(
        records = records,
        nowMillis = nowMillis,
        notificationPermissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        notificationsEnabled = notificationManager.areNotificationsEnabled(),
        channelExists = channel != null,
        channelBlocked = channel?.importance == NotificationManager.IMPORTANCE_NONE,
        channelImportance = channel?.importance ?: NotificationManager.IMPORTANCE_UNSPECIFIED,
        canScheduleExactAlarms = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
    )
}
