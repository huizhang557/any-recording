package com.example.any_recording.data

import android.content.Context
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Locally persisted visual overrides for favorite and pinned record cards. */
data class RecordAppearanceSettings(
    val favoriteColor: String = "#FFFFF0BF",
    val pinnedColor: String = "#FFD7E8FF",
    val regularColor: String = "#FFF5F5F5",
    val appBackgroundColor: String = "#FFFFFBFE"
)

class RecordAppearancePreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("record_appearance", Context.MODE_PRIVATE)

    fun current() = RecordAppearanceSettings(
        favoriteColor = preferences.getString(KEY_FAVORITE, RecordAppearanceSettings().favoriteColor).orEmpty(),
        pinnedColor = preferences.getString(KEY_PINNED, RecordAppearanceSettings().pinnedColor).orEmpty(),
        regularColor = preferences.getString(KEY_REGULAR, RecordAppearanceSettings().regularColor).orEmpty(),
        appBackgroundColor = preferences.getString(KEY_APP_BACKGROUND, RecordAppearanceSettings().appBackgroundColor).orEmpty()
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

    fun updateAppBackgroundColor(color: String) {
        require(com.example.any_recording.ui.theme.isValidCustomBackgroundColor(color))
        preferences.edit().putString(KEY_APP_BACKGROUND, color.uppercase()).apply()
    }

    fun changes(): Flow<RecordAppearanceSettings> = callbackFlow {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_FAVORITE || key == KEY_PINNED || key == KEY_REGULAR || key == KEY_APP_BACKGROUND) trySend(current())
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
    }
}
