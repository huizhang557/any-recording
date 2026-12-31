package com.example.any_recording.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import java.net.URI

private const val STORAGE_PREFERENCES = "user_storage_preferences"
private const val ROOT_TREE_URI = "root_tree_uri"
private const val BACKUP_TREE_URI = "backup_tree_uri"
private const val APK_TREE_URI = "apk_tree_uri"
const val PUBLIC_STORAGE_LOGICAL_ROOT = "Download/anyrecording"
const val PUBLIC_BACKUP_DISPLAY_PATH = "$PUBLIC_STORAGE_LOGICAL_ROOT/backup"
const val PUBLIC_APK_DISPLAY_PATH = "$PUBLIC_STORAGE_LOGICAL_ROOT/apk"

data class PublicStorageDirectories(
    val rootTreeUri: Uri,
    val backupTreeUri: Uri,
    val apkTreeUri: Uri,
    val backupDisplayPath: String = PUBLIC_BACKUP_DISPLAY_PATH,
    val apkDisplayPath: String = PUBLIC_APK_DISPLAY_PATH,
)

class StoragePreferences(context: Context) {
    private val preferences: SharedPreferences = context.applicationContext.getSharedPreferences(STORAGE_PREFERENCES, Context.MODE_PRIVATE)
    fun rootTreeUri(): Uri? = preferences.getString(ROOT_TREE_URI, null)?.let(Uri::parse)
    fun backupTreeUri(): Uri? = preferences.getString(BACKUP_TREE_URI, null)?.let(Uri::parse)
    fun apkTreeUri(): Uri? = preferences.getString(APK_TREE_URI, null)?.let(Uri::parse)
    fun setRootTreeUri(uri: Uri?) = put(ROOT_TREE_URI, uri)
    fun setBackupTreeUri(uri: Uri?) = put(BACKUP_TREE_URI, uri)
    fun setApkTreeUri(uri: Uri?) = put(APK_TREE_URI, uri)
    private fun put(key: String, uri: Uri?) { preferences.edit().apply { if (uri == null) remove(key) else putString(key, uri.toString()) }.apply() }
}

/** Normalizes a Download selection or a legacy child URI to the Download tree URI. */
fun downloadRootTreeUri(treeUri: Uri): Uri? = runCatching {
    val documentId = DocumentsContract.getTreeDocumentId(treeUri)
    val marker = "/anyrecording"
    val path = documentId.substringBefore(marker).removeSuffix("/")
    val rootId = if (path.substringAfterLast('/').equals("backup", true) || path.substringAfterLast('/').equals("apk", true)) {
        path.substringBeforeLast('/').substringBeforeLast('/').ifBlank { path }
    } else path
    require(rootId.isNotBlank())
    DocumentsContract.buildTreeDocumentUri(treeUri.authority ?: return null, rootId)
}.getOrNull()

private fun ensureChildDirectoryUnder(context: Context, treeUri: Uri, parentDocumentId: String, directoryName: String): Uri {
    val resolver = context.contentResolver
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
    resolver.query(childrenUri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE), null, null, null)?.use { cursor ->
        val idIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val nameIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val mimeIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
        while (cursor.moveToNext()) if (cursor.getString(nameIndex) == directoryName && cursor.getString(mimeIndex) == DocumentsContract.Document.MIME_TYPE_DIR) {
            return DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(idIndex))
        }
    }
    val parentDocument = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocumentId)
    return DocumentsContract.createDocument(resolver, parentDocument, DocumentsContract.Document.MIME_TYPE_DIR, directoryName) ?: error("无法创建目录：$directoryName")
}

/** Creates only missing fixed children below the original selected Download tree. */
fun ensureDefaultPublicDirectories(context: Context, rootTreeUri: Uri): PublicStorageDirectories {
    val root = downloadRootTreeUri(rootTreeUri) ?: error("无法确定 Download 根目录，请重新授权 Download")
    val rootId = DocumentsContract.getTreeDocumentId(root)
    require(!rootId.substringAfterLast('/').equals("backup", true) && !rootId.substringAfterLast('/').equals("apk", true)) { "请选择 Download 根目录" }
    val anyRecording = ensureChildDirectoryUnder(context, root, rootId, "anyrecording")
    val anyRecordingId = DocumentsContract.getDocumentId(anyRecording)
    val backup = ensureChildDirectoryUnder(context, root, anyRecordingId, "backup")
    val apk = ensureChildDirectoryUnder(context, root, anyRecordingId, "apk")
    return PublicStorageDirectories(root, backup, apk)
}

fun ensureDefaultBackupDirectory(context: Context, selectedTreeUri: Uri): Uri = ensureDefaultPublicDirectories(context, selectedTreeUri).backupTreeUri
fun ensureDefaultApkDirectory(context: Context, selectedTreeUri: Uri): Uri = ensureDefaultPublicDirectories(context, selectedTreeUri).apkTreeUri

fun safeDocumentFilename(version: String, prefix: String = "随手记"): String {
    val cleanVersion = version.filter { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' }.ifBlank { "latest" }.take(64)
    val cleanPrefix = prefix.filter { it.isLetterOrDigit() || it == '-' || it == '_' || it.code in 0x4e00..0x9fff }.ifBlank { "any-recording" }
    return "$cleanPrefix-v$cleanVersion.apk"
}

fun isSafeHttpsGitHubUrl(value: String?): Boolean { val uri = runCatching { URI(value?.trim().orEmpty()) }.getOrNull() ?: return false; val host = uri.host?.lowercase() ?: return false; return uri.scheme.equals("https", true) && (host == "github.com" || host == "www.github.com") && uri.userInfo == null && uri.fragment == null && uri.path.orEmpty().startsWith("/huizhang557/any-recording/") }
fun preferredDownloadUrl(assetUrl: String?, releaseUrl: String?, latestUrl: String): String? = listOf(assetUrl, releaseUrl, latestUrl).firstOrNull(::isSafeHttpsGitHubUrl)
fun documentDisplayName(uri: Uri?): String = uri?.let { PUBLIC_APK_DISPLAY_PATH } ?: "目录不可用，请授权 Download"
fun publicDirectoryDisplayPath(uri: Uri?, path: String): String = uri?.let { path } ?: "目录不可用，请授权 Download"
fun createTreeDocumentUri(context: Context, treeUri: Uri, filename: String, mimeType: String): Uri { val resolver = context.contentResolver; val treeDocument = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri)); return DocumentsContract.createDocument(resolver, treeDocument, mimeType, filename) ?: error("无法在所选目录创建文件") }
fun copyUri(context: Context, source: java.io.File, target: Uri) { context.contentResolver.openOutputStream(target, "w")?.use { output -> source.inputStream().use { input -> input.copyTo(output) } } ?: error("无法写入所选目录") }
