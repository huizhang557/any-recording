package com.example.any_recording.data

import android.content.Context
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Locally persisted visual overrides for record cards and the application theme. */
data class RecordAppearanceSettings(
    val favoriteColor: String = "#FFFFF0BF",
    val pinnedColor: String = "#FFD7E8FF",
    val regularColor: String = "#FFF5F5F5",
    val appBackgroundColor: String = "#FFFFFBFE",
    val eyeComfortEnabled: Boolean = false,
    val eyeComfortStrength: Float = 0.35f
)

class RecordAppearancePreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("record_appearance", Context.MODE_PRIVATE)

    fun current() = RecordAppearanceSettings(
        favoriteColor = preferences.getString(KEY_FAVORITE, RecordAppearanceSettings().favoriteColor).orEmpty(),
        pinnedColor = preferences.getString(KEY_PINNED, RecordAppearanceSettings().pinnedColor).orEmpty(),
        regularColor = preferences.getString(KEY_REGULAR, RecordAppearanceSettings().regularColor).orEmpty(),
        appBackgroundColor = preferences.getString(KEY_APP_BACKGROUND, RecordAppearanceSettings().appBackgroundColor).orEmpty(),
        eyeComfortEnabled = preferences.getBoolean(KEY_EYE_COMFORT_ENABLED, RecordAppearanceSettings().eyeComfortEnabled),
        eyeComfortStrength = preferences.getFloat(KEY_EYE_COMFORT_STRENGTH, RecordAppearanceSettings().eyeComfortStrength).coerceIn(0f, 1f)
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

    fun changes(): Flow<RecordAppearanceSettings> = callbackFlow {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_FAVORITE || key == KEY_PINNED || key == KEY_REGULAR || key == KEY_APP_BACKGROUND ||
                key == KEY_EYE_COMFORT_ENABLED || key == KEY_EYE_COMFORT_STRENGTH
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
    }
}
