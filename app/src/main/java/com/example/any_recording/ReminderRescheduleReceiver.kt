package com.example.any_recording

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.any_recording.data.RecordDatabase
import com.example.any_recording.data.RecordRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Restores persisted one-shot reminder alarms after device/time changes. */
class ReminderRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = RecordRepository(RecordDatabase.get(context.applicationContext))
                repository.recordsWithReminders().forEach { record ->
                    ReminderScheduler.sync(context.applicationContext, record)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
