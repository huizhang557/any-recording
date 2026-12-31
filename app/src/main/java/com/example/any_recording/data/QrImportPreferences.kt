package com.example.any_recording.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.security.MessageDigest

/** The default limit embedded in newly created QR codes. It applies per receiving device only. */
class QrImportLimitPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun currentMaxImports(): Int = preferences.getInt(KEY_DEFAULT_MAX_IMPORTS, DEFAULT_MAX_IMPORTS).coerceIn(MIN_IMPORTS, MAX_IMPORTS)

    fun updateDefaultMaxImports(maxImports: Int) {
        require(maxImports in MIN_IMPORTS..MAX_IMPORTS) { "二维码导入次数应在 $MIN_IMPORTS 到 $MAX_IMPORTS 之间" }
        preferences.edit().putInt(KEY_DEFAULT_MAX_IMPORTS, maxImports).apply()
    }

    fun changes(): Flow<Int> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_DEFAULT_MAX_IMPORTS) trySend(currentMaxImports())
        }
        trySend(currentMaxImports())
        preferences.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    companion object {
        const val MIN_IMPORTS = 1
        const val MAX_IMPORTS = 10
        const val DEFAULT_MAX_IMPORTS = 1
        fun adjustDefaultMaxImports(current: Int, delta: Int): Int =
            (current + delta).coerceIn(MIN_IMPORTS, MAX_IMPORTS)
        private const val PREFERENCES_NAME = "qr_import_limit_preferences"
        private const val KEY_DEFAULT_MAX_IMPORTS = "default_max_imports"
    }
}

/** Pure, synchronized counter policy; keeps validation and consume-after-success ordering testable on the JVM. */
class QrImportUsageTracker(private val read: (String) -> Int, private val write: (String, Int) -> Unit) {
    @Synchronized fun usedImports(key: String): Int = read(key).coerceAtLeast(0)
    @Synchronized fun remainingImports(key: String, maxImports: Int): Int = (maxImports - usedImports(key)).coerceAtLeast(0)
    @Synchronized fun canImport(key: String, maxImports: Int): Boolean = remainingImports(key, maxImports) > 0

    /** Call only after the corresponding Room save has completed successfully. */
    @Synchronized fun consumeAfterSuccess(key: String, maxImports: Int): Boolean {
        if (!canImport(key, maxImports)) return false
        write(key, usedImports(key) + 1)
        return true
    }
}

/** Per-device QR import accounting. Counts are intentionally not exported or synchronized. */
class QrImportUsageRepository(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val tracker = QrImportUsageTracker(
        read = { key -> preferences.getInt(key, 0) },
        write = { key, value -> check(preferences.edit().putInt(key, value).commit()) { "无法保存二维码导入次数" } }
    )

    fun usedImports(magic: String, shareId: String): Int = tracker.usedImports(key(magic, shareId))
    fun remainingImports(magic: String, shareId: String, maxImports: Int): Int = tracker.remainingImports(key(magic, shareId), maxImports)
    fun canImport(magic: String, shareId: String, maxImports: Int): Boolean = tracker.canImport(key(magic, shareId), maxImports)
    fun consumeAfterSuccess(magic: String, shareId: String, maxImports: Int): Boolean = tracker.consumeAfterSuccess(key(magic, shareId), maxImports)

    private fun key(magic: String, shareId: String): String = "usage_" + sha256("$magic|$shareId")

    private companion object {
        const val PREFERENCES_NAME = "qr_import_usage"
        fun sha256(value: String): String = MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
