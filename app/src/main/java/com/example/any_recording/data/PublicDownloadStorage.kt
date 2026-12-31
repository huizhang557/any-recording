package com.example.any_recording.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.OutputStream

const val PUBLIC_BACKUP_RELATIVE_PATH = "Download/anyrecording/backup/"
const val PUBLIC_APK_RELATIVE_PATH = "Download/anyrecording/apk/"
const val PUBLIC_BACKUP_DISPLAY_PATH = "Download/anyrecording/backup"
const val PUBLIC_APK_DISPLAY_PATH = "Download/anyrecording/apk"

data class PublicDownloadFile(val uri: Uri, val filename: String, val size: Long)

fun publicDirectoryFallbackPath(relativePath: String): String = relativePath.trimEnd('/')

/** Owns public backup/APK files without requiring a startup SAF grant. */
class PublicDownloadStorage(context: Context) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver

    fun createPendingDownload(filename: String, mimeType: String, relativePath: String): Uri {
        val safeName = safePublicFilename(filename)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, normalizeRelativePath(relativePath))
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            return resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("公共 Download 目录不可用")
        }
        val directory = File(appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), relativePath.substringAfter("Download/").trim('/'))
        check(directory.mkdirs() || directory.isDirectory) { "应用专用 Download 目录不可用" }
        return Uri.fromFile(File(directory, safeName))
    }

    fun findDownload(filename: String, relativePath: String): PublicDownloadFile? {
        val safeName = safePublicFilename(filename)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return runCatching {
                resolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME, MediaStore.Downloads.SIZE),
                    "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} = ?",
                    arrayOf(safeName, normalizeRelativePath(relativePath)),
                    "${MediaStore.Downloads.DATE_ADDED} DESC"
                )?.use { cursor ->
                    if (!cursor.moveToFirst()) null else {
                        val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID))
                        val name = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)) ?: safeName
                        val sizeIndex = cursor.getColumnIndex(MediaStore.Downloads.SIZE)
                        PublicDownloadFile(Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString()), name, if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else 0L)
                    }
                }
            }.getOrNull()
        }
        val file = File(appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), relativePath.substringAfter("Download/").trim('/')).resolve(safeName)
        return file.takeIf(File::isFile)?.let { PublicDownloadFile(Uri.fromFile(it), it.name, it.length()) }
    }

    fun findApk(filename: String): PublicDownloadFile? = findDownload(filename, PUBLIC_APK_RELATIVE_PATH)

    fun finish(uri: Uri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.scheme == "content") {
            resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        }
    }

    fun delete(uri: Uri): Boolean = if (uri.scheme == "file") File(uri.path.orEmpty()).delete() else resolver.delete(uri, null, null) > 0

    fun exists(uri: Uri): Boolean = if (uri.scheme == "file") File(uri.path.orEmpty()).isFile else resolver.query(uri, arrayOf(MediaStore.Downloads._ID), null, null, null)?.use { it.moveToFirst() } == true

    fun openOutputStream(uri: Uri): OutputStream = if (uri.scheme == "file") File(uri.path.orEmpty()).outputStream() else resolver.openOutputStream(uri, "w") ?: error("无法写入公共 Download 文件")

    fun canCreatePending(filename: String, mimeType: String, relativePath: String): Boolean = runCatching { val uri = createPendingDownload(filename, mimeType, relativePath); delete(uri); true }.getOrDefault(false)

    /**
     * Returns an intent for the most recent file in the fixed public directory.
     * MediaStore does not expose a generic directory URI, so an empty directory has no intent.
     */
    fun openDirectoryIntent(relativePath: String): Intent? = runCatching {
        val recentFile = findMostRecentDownload(relativePath) ?: return@runCatching null
        openFileIntent(recentFile)
    }.getOrNull()

    fun openDirectoryOrFallback(context: Context, relativePath: String, onFallback: (String) -> Unit = {}): String {
        val displayPath = publicDirectoryFallbackPath(relativePath)
        val intent = openDirectoryIntent(relativePath)
        if (intent == null || runCatching { context.startActivity(intent) }.isFailure) onFallback(displayPath)
        return displayPath
    }

    private fun findMostRecentDownload(relativePath: String): PublicDownloadFile? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME, MediaStore.Downloads.SIZE),
                "${MediaStore.Downloads.RELATIVE_PATH} = ?",
                arrayOf(normalizeRelativePath(relativePath)),
                "${MediaStore.Downloads.DATE_ADDED} DESC"
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID))
                val name = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)) ?: "download"
                val sizeIndex = cursor.getColumnIndex(MediaStore.Downloads.SIZE)
                PublicDownloadFile(
                    Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString()),
                    name,
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else 0L
                )
            }
        }.getOrNull()
    }

    companion object {
        const val DIRECTORY_OPEN_ACTION = Intent.ACTION_VIEW

        fun openFileIntent(file: PublicDownloadFile): Intent = Intent(DIRECTORY_OPEN_ACTION).apply {
            setDataAndType(file.uri, mimeTypeFor(file.filename))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        private fun mimeTypeFor(filename: String): String = when (filename.substringAfterLast('.', "").lowercase()) {
            "apk" -> "application/vnd.android.package-archive"
            "json" -> "application/json"
            "anyrec" -> "application/octet-stream"
            else -> "application/octet-stream"
        }

        fun safePublicFilename(filename: String): String {
            val normalized = filename.trim().replace(Regex("[^A-Za-z0-9._-]"), "_").trim('.').take(127)
            return normalized.takeIf { it.isNotBlank() && it.any(Char::isLetterOrDigit) } ?: "download"
        }
        private fun normalizeRelativePath(path: String): String = path.trimEnd('/') + "/"
    }
}
