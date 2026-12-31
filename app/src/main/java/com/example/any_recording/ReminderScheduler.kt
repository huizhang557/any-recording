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
import android.media.AudioAttributes
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import com.example.any_recording.data.Record
import com.example.any_recording.data.ReminderAlertMode
import com.example.any_recording.data.ReminderPreferences
import kotlinx.coroutines.launch

/** Calculates and schedules one non-exact local notification for a record's selected due-date offset. */
object ReminderScheduler {
    private const val EXTRA_RECORD_ID = "record_id"
    private const val EXTRA_RECORD_TITLE = "record_title"
    private const val OVERDUE_PREFERENCES = "reminder_overdue_delivery"
    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1_000L
    private val supportedOffsets = setOf(0, 3, 7, 30)

    /** Returns a future reminder time, or null when the record cannot produce a valid reminder. */
    @VisibleForTesting
    fun triggerAtMillis(dueAt: Long?, offsetDays: Int, nowMillis: Long): Long? {
        if (dueAt == null || offsetDays !in supportedOffsets) return null
        val triggerAt = dueAt - offsetDays * MILLIS_PER_DAY
        return triggerAt.takeIf { it > nowMillis }
    }

    /** True when a valid reminder time has arrived and should be delivered once for this schedule. */
    @VisibleForTesting
    fun shouldDeliverOverdue(triggerAtMillis: Long?, nowMillis: Long, delivered: Boolean): Boolean =
        triggerAtMillis != null && triggerAtMillis <= nowMillis && !delivered

    fun scheduleMode(canScheduleExactAlarms: Boolean): String = if (canScheduleExactAlarms) "精确闹钟" else "非精确闹钟（兼容回退）"

    fun sync(context: Context, record: Record, nowMillis: Long = System.currentTimeMillis()) {
        cancel(context, record.id)
        if (!record.reminderEnabled || record.reminderCompleted || record.todoCompleted || record.id == 0L) return
        val triggerAt = record.dueAt?.let { it - record.reminderOffsetDays * MILLIS_PER_DAY } ?: return
        if (triggerAt <= nowMillis) {
            val preferences = context.getSharedPreferences(OVERDUE_PREFERENCES, Context.MODE_PRIVATE)
            val key = "${record.id}:$triggerAt"
            val delivered = preferences.getBoolean(key, false)
            if (shouldDeliverOverdue(triggerAt, nowMillis, delivered)) {
                preferences.edit().putBoolean(key, true).apply()
                ReminderReceiver().onReceive(context, alarmIntent(context, record))
            }
            return
        }
        createNotificationChannel(context, ReminderPreferences(context).currentMode())
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val pendingIntent = alarmPendingIntent(context, record)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    fun cancel(context: Context, recordId: Long) {
        if (recordId == 0L) return
        val pendingIntent = existingAlarmPendingIntent(context, recordId) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(pendingIntent)
        pendingIntent.cancel()
    }

    /** Channels use stable, separate IDs because Android O+ does not permit silent behavior changes after creation. */
    internal fun createNotificationChannel(context: Context, mode: ReminderAlertMode) {
        val channel = NotificationChannel(mode.channelId, mode.channelName, NotificationManager.IMPORTANCE_DEFAULT).apply {
            when (mode) {
                ReminderAlertMode.DEFAULT -> {
                    setSound(null, null)
                    enableVibration(false)
                }
                ReminderAlertMode.VIBRATE -> {
                    setSound(null, null)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 250, 150, 250)
                }
                ReminderAlertMode.RING -> {
                    setSound(
                        Settings.System.DEFAULT_NOTIFICATION_URI,
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build()
                    )
                    enableVibration(false)
                }
            }
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun alarmIntent(context: Context, record: Record): Intent = Intent(context, ReminderReceiver::class.java).apply {
        data = reminderUri(record.id)
        putExtra(EXTRA_RECORD_ID, record.id)
        putExtra(EXTRA_RECORD_TITLE, record.title)
    }

    internal fun alarmPendingIntent(context: Context, record: Record): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode(record.id),
        alarmIntent(context, record),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun existingAlarmPendingIntent(context: Context, recordId: Long): PendingIntent? = PendingIntent.getBroadcast(
        context,
        requestCode(recordId),
        Intent(context, ReminderReceiver::class.java).apply { data = reminderUri(recordId) },
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
    )

    internal fun reminderData(recordId: Long): Uri = Uri.parse(reminderDataString(recordId))
    internal fun reminderDataString(recordId: Long): String = "any-recording://reminder/$recordId"
    internal fun requestCodeFor(recordId: Long): Int = recordId.hashCode()

    private fun reminderUri(recordId: Long): Uri = reminderData(recordId)
    private fun requestCode(recordId: Long): Int = requestCodeFor(recordId)

    internal fun recordId(intent: Intent): Long = intent.getLongExtra(EXTRA_RECORD_ID, 0L)
    internal fun recordTitle(intent: Intent): String = intent.getStringExtra(EXTRA_RECORD_TITLE).orEmpty()
}

/** Posts the due notification and routes notification taps directly to the matching note detail screen. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val recordId = ReminderScheduler.recordId(intent)
        if (recordId == 0L) return
        val pendingResult = runCatching { goAsync() }.getOrNull()
        if (pendingResult == null) {
            Log.w("ReminderReceiver", "Unable to acquire async broadcast result; skipping reminder $recordId")
            return
        }
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val storedRecord = runCatching {
                    com.example.any_recording.data.RecordRepository(
                        com.example.any_recording.data.RecordDatabase.get(appContext),
                    ).recordSnapshot(recordId)
                }.getOrNull()
                val title = storedRecord?.title?.ifBlank { null }
                    ?: ReminderScheduler.recordTitle(intent).ifBlank { "待处理提醒" }
                postNotification(appContext, recordId, title)
            } catch (exception: Exception) {
                Log.e("ReminderReceiver", "Failed to deliver reminder $recordId", exception)
            } finally {
                runCatching { pendingResult.finish() }
                    .onFailure { exception -> Log.e("ReminderReceiver", "Failed to finish reminder broadcast $recordId", exception) }
            }
        }
    }

    private fun postNotification(context: Context, recordId: Long, title: String) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            Log.w("ReminderReceiver", "Notification permission is not granted; reminder $recordId was not posted")
            return
        }
        val mode = ReminderPreferences(context).currentMode()
        ReminderScheduler.createNotificationChannel(context, mode)
        val contentIntent = PendingIntent.getActivity(
            context,
            ReminderScheduler.requestCodeFor(recordId),
            MainActivity.openRecordIntent(context, recordId).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = android.app.Notification.Builder(context, mode.channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText("到期提醒")
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java)
            .notify(ReminderScheduler.requestCodeFor(recordId), notification)
    }
}
