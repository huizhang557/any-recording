package com.example.any_recording

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import com.example.any_recording.data.Record

/** Calculates and schedules one local notification for a record's selected due-date offset. */
object ReminderScheduler {
    const val REMINDER_CHANNEL_ID = "due_reminders"
    private const val REMINDER_CHANNEL_NAME = "到期提醒"
    private const val EXTRA_RECORD_ID = "record_id"
    private const val EXTRA_RECORD_TITLE = "record_title"
    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1_000L
    private val supportedOffsets = setOf(0, 3, 7, 30)

    /** Returns a future reminder time, or null when the record cannot produce a valid reminder. */
    @VisibleForTesting
    fun triggerAtMillis(dueAt: Long?, offsetDays: Int, nowMillis: Long): Long? {
        if (dueAt == null || offsetDays !in supportedOffsets) return null
        val triggerAt = dueAt - offsetDays * MILLIS_PER_DAY
        return triggerAt.takeIf { it > nowMillis }
    }

    fun sync(context: Context, record: Record, nowMillis: Long = System.currentTimeMillis()) {
        cancel(context, record.id)
        if (!record.reminderEnabled || record.reminderCompleted || record.todoCompleted || record.id == 0L) return
        val triggerAt = triggerAtMillis(record.dueAt, record.reminderOffsetDays, nowMillis) ?: return
        createNotificationChannel(context)
        context.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, alarmPendingIntent(context, record))
    }

    fun cancel(context: Context, recordId: Long) {
        if (recordId == 0L) return
        val pendingIntent = existingAlarmPendingIntent(context, recordId) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(pendingIntent)
        pendingIntent.cancel()
    }

    internal fun createNotificationChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(REMINDER_CHANNEL_ID, REMINDER_CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    internal fun alarmPendingIntent(context: Context, record: Record): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode(record.id),
        Intent(context, ReminderReceiver::class.java).apply {
            data = reminderUri(record.id)
            putExtra(EXTRA_RECORD_ID, record.id)
            putExtra(EXTRA_RECORD_TITLE, record.title)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun existingAlarmPendingIntent(context: Context, recordId: Long): PendingIntent? = PendingIntent.getBroadcast(
        context,
        requestCode(recordId),
        Intent(context, ReminderReceiver::class.java).apply { data = reminderUri(recordId) },
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )

    private fun reminderUri(recordId: Long): Uri = Uri.parse("any-recording://reminder/$recordId")
    private fun requestCode(recordId: Long): Int = recordId.hashCode()

    internal fun recordId(intent: Intent): Long = intent.getLongExtra(EXTRA_RECORD_ID, 0L)
    internal fun recordTitle(intent: Intent): String = intent.getStringExtra(EXTRA_RECORD_TITLE).orEmpty()
}

/** Posts the due notification and routes notification taps directly to the matching note detail screen. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val recordId = ReminderScheduler.recordId(intent)
        if (recordId == 0L || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ReminderScheduler.createNotificationChannel(context)
        val title = ReminderScheduler.recordTitle(intent).ifBlank { "待处理提醒" }
        val contentIntent = PendingIntent.getActivity(
            context,
            recordId.hashCode(),
            Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_RECORD
                putExtra(MainActivity.EXTRA_RECORD_ID, recordId)
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = android.app.Notification.Builder(context, ReminderScheduler.REMINDER_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText("到期提醒")
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(recordId.hashCode(), notification)
    }
}
