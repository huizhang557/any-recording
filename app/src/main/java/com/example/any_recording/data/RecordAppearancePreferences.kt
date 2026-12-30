package com.example.any_recording.data

import android.content.Context
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

enum class FolderSwipeDirection {
    LEFT_TO_PREVIOUS,
    LEFT_TO_NEXT;

    companion object {
        const val DEFAULT_STORAGE_VALUE = "LEFT_TO_NEXT"

        fun fromStorage(value: String?): FolderSwipeDirection =
            entries.firstOrNull { it.name == value } ?: LEFT_TO_NEXT
    }
}

/** Locally persisted visual overrides and navigation preferences for the record UI. */
data class RecordAppearanceSettings(
    val favoriteColor: String = "#FFFFF0BF",
    val pinnedColor: String = "#FFD7E8FF",
    val regularColor: String = "#FFF5F5F5",
    val appBackgroundColor: String = "#FFFFFBFE",
    val eyeComfortEnabled: Boolean = false,
    val eyeComfortStrength: Float = 0.35f,
    val folderSwipeDirection: FolderSwipeDirection = FolderSwipeDirection.LEFT_TO_NEXT
)

class RecordAppearancePreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("record_appearance", Context.MODE_PRIVATE)

    fun current() = RecordAppearanceSettings(
        favoriteColor = preferences.getString(KEY_FAVORITE, RecordAppearanceSettings().favoriteColor).orEmpty(),
        pinnedColor = preferences.getString(KEY_PINNED, RecordAppearanceSettings().pinnedColor).orEmpty(),
        regularColor = preferences.getString(KEY_REGULAR, RecordAppearanceSettings().regularColor).orEmpty(),
        appBackgroundColor = preferences.getString(KEY_APP_BACKGROUND, RecordAppearanceSettings().appBackgroundColor).orEmpty(),
        eyeComfortEnabled = preferences.getBoolean(KEY_EYE_COMFORT_ENABLED, RecordAppearanceSettings().eyeComfortEnabled),
        eyeComfortStrength = preferences.getFloat(KEY_EYE_COMFORT_STRENGTH, RecordAppearanceSettings().eyeComfortStrength).coerceIn(0f, 1f),
        folderSwipeDirection = FolderSwipeDirection.fromStorage(preferences.getString(KEY_FOLDER_SWIPE_DIRECTION, FolderSwipeDirection.DEFAULT_STORAGE_VALUE))
    )

    fun updateFavoriteColor(color: String) {
        require(com.example.any_recording.ui.theme.isValidCustomBackgroundColor(color))
        preferences.edit().putString(KEY_FAVORITE, color.uppercase()).apply()
    }

    fun updatePinnedColor(color: String) {
        require(com.example.any_recording.ui.theme.isValidCustomBackgroundColor(color))
        preferences.edit().putString(KEY_PINNED, color.uppercase()).apply()
    }

    fun updateRegularColor(color: String) {
        require(com.example.any_recording.ui.theme.isValidCustomBackgroundColor(color))
        preferences.edit().putString(KEY_REGULAR, color.uppercase()).apply()
    }

    fun resetNoteBackgroundColors() {
        val defaults = RecordAppearanceSettings()
        preferences.edit()
            .putString(KEY_FAVORITE, defaults.favoriteColor)
            .putString(KEY_PINNED, defaults.pinnedColor)
            .putString(KEY_REGULAR, defaults.regularColor)
            .apply()
    }

    fun updateAppBackgroundColor(color: String) {
        require(com.example.any_recording.ui.theme.isValidCustomBackgroundColor(color))
        preferences.edit().putString(KEY_APP_BACKGROUND, color.uppercase()).apply()
    }

    fun resetAppBackgroundColor() {
        preferences.edit().putString(KEY_APP_BACKGROUND, RecordAppearanceSettings().appBackgroundColor).apply()
    }

    fun updateEyeComfortEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_EYE_COMFORT_ENABLED, enabled).apply()
    }

    fun updateEyeComfortStrength(strength: Float) {
        preferences.edit().putFloat(KEY_EYE_COMFORT_STRENGTH, strength.coerceIn(0f, 1f)).apply()
    }

    fun updateFolderSwipeDirection(direction: FolderSwipeDirection) {
        preferences.edit().putString(KEY_FOLDER_SWIPE_DIRECTION, direction.name).apply()
    }

    fun changes(): Flow<RecordAppearanceSettings> = callbackFlow {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_FAVORITE || key == KEY_PINNED || key == KEY_REGULAR || key == KEY_APP_BACKGROUND ||
                key == KEY_EYE_COMFORT_ENABLED || key == KEY_EYE_COMFORT_STRENGTH || key == KEY_FOLDER_SWIPE_DIRECTION
            ) trySend(current())
        }
        trySend(current())
        preferences.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    private companion object {
        const val KEY_FAVORITE = "favorite_background_color"
        const val KEY_PINNED = "pinned_background_color"
        const val KEY_REGULAR = "regular_background_color"
        const val KEY_APP_BACKGROUND = "app_background_color"
        const val KEY_EYE_COMFORT_ENABLED = "eye_comfort_enabled"
        const val KEY_EYE_COMFORT_STRENGTH = "eye_comfort_strength"
        const val KEY_FOLDER_SWIPE_DIRECTION = "folder_swipe_direction"
    }
}
