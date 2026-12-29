package com.example.any_recording.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

enum class ReminderAlertMode(
    val storageValue: String,
    val channelId: String,
    val channelName: String
) {
    DEFAULT("default", "due_reminders_default", "到期提醒（默认通知栏）"),
    VIBRATE("vibrate", "due_reminders_vibrate", "到期提醒（震动）"),
    RING("ring", "due_reminders_ring", "到期提醒（响铃）");

    companion object {
        fun fromStorage(value: String?): ReminderAlertMode =
            entries.firstOrNull { it.storageValue == value } ?: DEFAULT
    }
}

/** Stores the selected local reminder alert behavior in an app-private preference file. */
class ReminderPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun currentMode(): ReminderAlertMode = ReminderAlertMode.fromStorage(preferences.getString(KEY_ALERT_MODE, null))

    fun updateMode(mode: ReminderAlertMode) {
        preferences.edit().putString(KEY_ALERT_MODE, mode.storageValue).apply()
    }

    fun changes(): Flow<ReminderAlertMode> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_ALERT_MODE) trySend(currentMode())
        }
        trySend(currentMode())
        preferences.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    private companion object {
        const val PREFERENCES_NAME = "reminder_preferences"
        const val KEY_ALERT_MODE = "alert_mode"
    }
}
