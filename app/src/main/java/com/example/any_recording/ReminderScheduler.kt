package com.example.any_recording

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordDatabase
import com.example.any_recording.data.reminderTriggerAt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object ReminderScheduler {
    private const val ACTION_REMINDER = "com.example.any_recording.ACTION_REMINDER"
    private const val EXTRA_RECORD_ID = "record_id"
    private const val REQUEST_CODE_MASK = 0x7FFF_FFFF

    fun sync(context: Context, record: Record) {
        cancel(context, record.id)
        if (!record.reminderEnabled || record.reminderCompleted || record.dueAt == null) return

        val triggerAt = reminderTriggerAt(
            dueAt = record.dueAt,
            offsetDays = record.reminderOffsetDays,
            now = System.currentTimeMillis()
        )
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            pendingIntent(context, record.id)
        )
    }

    fun cancel(context: Context, recordId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager.cancel(pendingIntent(context, recordId))
    }

    private fun pendingIntent(context: Context, recordId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMINDER
            putExtra(EXTRA_RECORD_ID, recordId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode(recordId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun requestCode(recordId: Long): Int =
        ((recordId xor (recordId ushr 32)).toInt() and REQUEST_CODE_MASK).coerceAtMost(Int.MAX_VALUE - 2)

    internal fun notificationId(recordId: Long): Int = requestCode(recordId) + 1

    internal fun recordId(intent: Intent): Long = intent.getLongExtra(EXTRA_RECORD_ID, 0L)
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.example.any_recording.ACTION_REMINDER") return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val record = RecordDatabase.get(context).recordDao()
                    .get(ReminderScheduler.recordId(intent))
                if (record != null && record.reminderEnabled && !record.reminderCompleted) {
                    ReminderNotification.show(context, record)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

private object ReminderNotification {
    private const val CHANNEL_ID = "due_reminders"

    fun show(context: Context, record: Record) {
        val notificationManager = NotificationManagerCompat.from(context)
        if (!notificationManager.areNotificationsEnabled()) return

        createChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.reminder_notification_default_title))
            .setContentText(context.getString(R.string.reminder_notification_message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        try {
            notificationManager.notify(ReminderScheduler.notificationId(record.id), notification)
        } catch (_: SecurityException) {
            // Notification permission may be revoked after the enabled check.
        }
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }
}
