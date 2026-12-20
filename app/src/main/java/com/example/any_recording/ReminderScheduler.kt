package com.example.any_recording

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.WorkManager
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordDatabase
import com.example.any_recording.data.reminderTriggerAt
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val inputRecordId = "record_id"
    private const val workPrefix = "record-reminder-"
    fun sync(context: Context, record: Record) {
        val workManager = WorkManager.getInstance(context)
        val workName = workPrefix + record.id
        if (!record.reminderEnabled || record.reminderCompleted || record.dueAt == null) {
            workManager.cancelUniqueWork(workName)
            return
        }
        val delay = (reminderTriggerAt(record.dueAt, record.reminderOffsetDays, System.currentTimeMillis()) - System.currentTimeMillis()).coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putLong(inputRecordId, record.id).build())
            .build()
        workManager.enqueueUniqueWork(workName, ExistingWorkPolicy.REPLACE, request)
    }
    fun cancel(context: Context, recordId: Long) = WorkManager.getInstance(context).cancelUniqueWork(workPrefix + recordId)
    internal fun recordId(inputData: Data): Long = inputData.getLong(inputRecordId, 0L)
}

class ReminderWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val record = RecordDatabase.get(applicationContext).recordDao().get(ReminderScheduler.recordId(inputData))
            ?: return Result.success()
        if (!record.reminderEnabled || record.reminderCompleted || record.dueAt == null) return Result.success()
        createChannel(applicationContext)
        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(record.title.ifBlank { applicationContext.getString(R.string.reminder_notification_default_title) })
            .setContentText(applicationContext.getString(R.string.reminder_notification_message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(applicationContext).notify(record.id.toInt(), notification)
        } catch (_: SecurityException) {
            return Result.success()
        }
        return Result.success()
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(channelId, context.getString(R.string.reminder_channel_name), NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    private companion object { const val channelId = "due_reminders" }
}
