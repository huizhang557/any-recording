package com.example.any_recording.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Stores the optional in-app browser setting locally on the device. */
data class BrowserSettings(
    val enabled: Boolean = false,
    val url: String = BrowserPreferences.DEFAULT_URL
)

class BrowserPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    fun current(): BrowserSettings = BrowserSettings(
        enabled = preferences.getBoolean(KEY_ENABLED, false),
        url = preferences.getString(KEY_URL, DEFAULT_URL).orEmpty()
    )

    fun update(settings: BrowserSettings) {
        require(isValidUrl(settings.url)) { "请输入有效的 http 或 https 地址" }
        preferences.edit()
            .putBoolean(KEY_ENABLED, settings.enabled)
            .putString(KEY_URL, settings.url.trim())
            .apply()
    }

    fun changes(): Flow<BrowserSettings> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_ENABLED || key == KEY_URL) trySend(current())
        }
        trySend(current())
        preferences.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    companion object {
        const val DEFAULT_URL = "https://www.example.com"
        private const val PREFERENCES_NAME = "browser_preferences"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_URL = "url"

        fun isValidUrl(value: String): Boolean {
            val uri = Uri.parse(value.trim())
            return uri.scheme in setOf("http", "https") && !uri.host.isNullOrBlank()
        }
    }
}
