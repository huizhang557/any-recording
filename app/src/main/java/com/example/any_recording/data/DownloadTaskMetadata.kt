package com.example.any_recording.data

import org.json.JSONObject
import java.net.URI

/** Stable on-disk identifiers; UI text must not be persisted. */
enum class PersistedDownloadState(val id: String) {
    DOWNLOADING_INTERRUPTED("DOWNLOADING_INTERRUPTED"), PAUSED("PAUSED"), COMPLETED("COMPLETED"), FAILED("FAILED");
    companion object { fun fromId(value: String?): PersistedDownloadState? = entries.firstOrNull { it.id == value } }
}

data class DownloadTaskMetadata(
    val version: String,
    val url: String,
    val isRollback: Boolean,
    val state: PersistedDownloadState,
    val downloadedBytes: Long,
    val totalBytes: Long?,
    val temporaryFilename: String,
    val completedFilename: String?,
    val timestamp: Long,
    val completedUri: String? = null
)

object DownloadTaskMetadataCodec {
    private const val FORMAT_VERSION = 2
    private val safeFilename = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")
    fun encode(metadata: DownloadTaskMetadata): String = JSONObject().apply {
        put("formatVersion", FORMAT_VERSION)
        put("version", metadata.version); put("url", metadata.url); put("isRollback", metadata.isRollback)
        put("state", metadata.state.id); put("downloadedBytes", metadata.downloadedBytes.coerceAtLeast(0L))
        metadata.totalBytes?.let { put("totalBytes", it.coerceAtLeast(0L)) }
        put("temporaryFilename", metadata.temporaryFilename)
        metadata.completedFilename?.let { put("completedFilename", it) }
        metadata.completedUri?.let { put("completedUri", it) }
        put("timestamp", metadata.timestamp.coerceAtLeast(0L))
    }.toString()
    fun decode(raw: String): DownloadTaskMetadata? = runCatching {
        val json = JSONObject(raw)
        require(json.optInt("formatVersion", 1) in 1..FORMAT_VERSION)
        val version = json.getString("version").trim(); val url = json.getString("url").trim()
        val state = PersistedDownloadState.fromId(json.getString("state")) ?: return null
        val temporary = json.getString("temporaryFilename")
        val completed = json.optString("completedFilename").takeIf { it.isNotBlank() }
        val completedUri = json.optString("completedUri").takeIf { it.isNotBlank() }
        require(version.isNotEmpty() && isTrustedDownloadUrl(url) && isSafeFilename(temporary))
        require(completed == null || isSafeFilename(completed))
        DownloadTaskMetadata(version, url, json.optBoolean("isRollback", false), state,
            json.optLong("downloadedBytes", 0L).coerceAtLeast(0L),
            if (json.has("totalBytes")) json.optLong("totalBytes").coerceAtLeast(0L) else null,
            temporary, completed, json.optLong("timestamp", 0L).coerceAtLeast(0L), completedUri)
    }.getOrNull()
    fun isSafeFilename(value: String): Boolean = safeFilename.matches(value) && value != "." && value != ".." && !value.contains('/') && !value.contains('\\')
    fun isTrustedDownloadUrl(value: String): Boolean { val uri = runCatching { URI(value) }.getOrNull() ?: return false; return isSafeGitHubReleaseUrl(value) && uri.fragment == null && uri.userInfo == null }
}

enum class DownloadTargetKind { PRIVATE_FILE, SAF_CONTENT_URI }

data class CompletedTargetMetadata(val kind: DownloadTargetKind, val filename: String, val displayPath: String, val uri: String? = null) {
    init { require(kind == DownloadTargetKind.PRIVATE_FILE || !uri.isNullOrBlank()) }
}
fun completedTargetRoundTrip(target: CompletedTargetMetadata): CompletedTargetMetadata = target
