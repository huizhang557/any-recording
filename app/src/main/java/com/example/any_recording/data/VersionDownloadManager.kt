package com.example.any_recording.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.any_recording.MainActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

sealed interface DownloadState {
    data object Idle : DownloadState
    data object Preparing : DownloadState
    data class Downloading(val downloaded: Long, val total: Long?, val percent: Int?, val version: String) : DownloadState
    data class Paused(val downloaded: Long, val total: Long?, val percent: Int?, val version: String) : DownloadState
    data class Interrupted(val downloaded: Long, val total: Long?, val percent: Int?, val version: String, val isRollback: Boolean) : DownloadState
    data class Completed(
        val file: File?, val version: String, val isRollback: Boolean,
        val filename: String = file?.name ?: "update.apk",
        val displayPath: String = "应用专用 Download/update-download",
        val contentUri: Uri? = null,
        val available: Boolean = true
    ) : DownloadState {
        constructor(file: File, version: String, isRollback: Boolean, filename: String = file.name, displayPath: String = "应用专用 Download/update-download") : this(file, version, isRollback, filename, displayPath, null)
        val isContentUri: Boolean get() = contentUri != null
    }
    data class Failed(val message: String, val version: String) : DownloadState
    data class Cancelled(val version: String) : DownloadState
}

enum class DownloadAction { Cancel, Pause, Resume, Retry, Delete, Install, Cleanup, Dismiss }
fun downloadActions(state: DownloadState): List<DownloadAction> = when (state) {
    DownloadState.Preparing -> listOf(DownloadAction.Cancel, DownloadAction.Resume, DownloadAction.Retry)
    is DownloadState.Downloading -> listOf(DownloadAction.Cancel, DownloadAction.Pause, DownloadAction.Retry)
    is DownloadState.Paused, is DownloadState.Interrupted -> listOf(DownloadAction.Cancel, DownloadAction.Resume, DownloadAction.Retry)
    is DownloadState.Completed -> listOf(DownloadAction.Delete, DownloadAction.Install, DownloadAction.Retry)
    is DownloadState.Failed, is DownloadState.Cancelled -> listOf(DownloadAction.Cleanup, DownloadAction.Retry, DownloadAction.Dismiss)
    else -> emptyList()
}
fun requiresDownloadConfirmation(state: DownloadState, action: DownloadAction): Boolean = when (action) {
    DownloadAction.Pause, DownloadAction.Resume, DownloadAction.Cleanup, DownloadAction.Dismiss -> false
    else -> true
}
fun downloadPercent(downloaded: Long, total: Long?): Int? = total?.takeIf { it > 0L }?.let { (downloaded * 100L / it).toInt().coerceIn(0, 100) }
fun isSameDownload(state: DownloadState, version: String, url: String, activeUrl: String?): Boolean = activeUrl == url && state is DownloadState.Downloading && state.version == version

fun safeDocumentFilename(version: String): String = "随手记-v${PublicDownloadStorage.safePublicFilename(version)}.apk"

class VersionDownloadManager(private val context: Context, private val scope: CoroutineScope) {
    companion object { const val CHANNEL_ID = "version_update_downloads"; private const val CHANNEL_NAME = "版本更新下载"; private const val NOTIFICATION_ID = 1700; private const val DOWNLOAD_DIR = "update-download"; private const val PREFS = "version_download_task"; private const val META = "metadata"; private const val TREE_URI = "storage_tree_uri"; private const val MAX_REDIRECTS = 5 }
    private data class Task(val version: String, val url: String, val release: VersionRelease, val isRollback: Boolean, val token: String = UUID.randomUUID().toString())
    private class PauseRequested : Exception()
    private val _state = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val state: StateFlow<DownloadState> = _state.asStateFlow()
    private var job: Job? = null
    private var task: Task? = null
    @Volatile private var pauseRequested = false
    @Volatile private var cancelRequested = false
    private val connectivityChecker = VersionConnectivityChecker()
    private val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val storagePreferences = StoragePreferences(context)
    private val storage = PublicDownloadStorage(context)
    private val downloadDirectory: File by lazy { File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir, DOWNLOAD_DIR).apply { mkdirs() } }
    init { scope.launch { restore() } }

    fun setApkTreeUri(uri: Uri?) { storagePreferences.setApkTreeUri(uri) }
    fun apkTreeUri(): Uri? = storagePreferences.apkTreeUri()
    fun setStorageTreeUri(uri: Uri?) { preferences.edit().putString(TREE_URI, uri?.toString()).apply() }

    private fun restore() {
        val metadata = preferences.getString(META, null)?.let(DownloadTaskMetadataCodec::decode) ?: return
        val temporary = safeFile(metadata.temporaryFilename)
        val completedFile = metadata.completedFilename?.let(::safeFile)
        val completedUri = metadata.completedUri?.let(Uri::parse)
        if (metadata.state == PersistedDownloadState.COMPLETED) {
            val filename = metadata.completedFilename ?: safeDocumentFilename(metadata.version)
            val found = storage.findApk(filename)
            val available = found != null
            val release = restoredRelease(metadata); task = Task(metadata.version, metadata.url, release, metadata.isRollback)
            _state.value = DownloadState.Completed(null, metadata.version, metadata.isRollback, filename, PUBLIC_APK_DISPLAY_PATH, found?.uri, available)
        } else if (temporary?.isFile == true) {
            val release = restoredRelease(metadata); task = Task(metadata.version, metadata.url, release, metadata.isRollback); val bytes = temporary.length()
            _state.value = if (metadata.state == PersistedDownloadState.PAUSED) DownloadState.Paused(bytes, metadata.totalBytes, downloadPercent(bytes, metadata.totalBytes), metadata.version) else DownloadState.Interrupted(bytes, metadata.totalBytes, downloadPercent(bytes, metadata.totalBytes), metadata.version, metadata.isRollback)
        } else { clearMetadata(); _state.value = DownloadState.Idle }
    }

    fun refreshFileState() {
        val completed = _state.value as? DownloadState.Completed ?: return
        val filename = completed.filename
        val found = storage.findApk(filename)
        if (found == null) {
            _state.value = completed.copy(file = null, contentUri = null, available = false)
        } else if (!completed.available || completed.contentUri != found.uri) {
            _state.value = completed.copy(file = null, contentUri = found.uri, available = true)
        }
    }

    private fun existingApk(release: VersionRelease): PublicDownloadFile? =
        storage.findApk(safeDocumentFilename(release.latestVersion))

    fun start(release: VersionRelease, isRollback: Boolean = false) {
        val url = release.apkUrl ?: run { _state.value = DownloadState.Failed("该版本没有可下载的 APK", release.latestVersion); return }
        if (!DownloadTaskMetadataCodec.isTrustedDownloadUrl(url)) { _state.value = DownloadState.Failed("下载地址不受信任", release.latestVersion); return }
        existingApk(release)?.let { existing ->
            job?.cancel()
            task = Task(release.latestVersion, url, release, isRollback)
            persist(DownloadTaskMetadata(release.latestVersion, url, isRollback, PersistedDownloadState.COMPLETED, existing.size, release.apkSizeBytes, temporaryName(release.latestVersion), existing.filename, System.currentTimeMillis(), existing.uri.toString()))
            _state.value = DownloadState.Completed(null, release.latestVersion, isRollback, existing.filename, PUBLIC_APK_DISPLAY_PATH, existing.uri, true)
            return
        }
        job?.cancel(); task = Task(release.latestVersion, url, release, isRollback); pauseRequested = false; cancelRequested = false; launchDownload(task!!, false)
    }
    fun resume() { val current = task ?: return; if (_state.value !is DownloadState.Paused && _state.value !is DownloadState.Interrupted) return; pauseRequested = false; cancelRequested = false; launchDownload(current, true) }
    fun pause() { if (_state.value is DownloadState.Downloading) pauseRequested = true }
    fun cancel() { val current = task ?: return; if (_state.value !is DownloadState.Preparing && _state.value !is DownloadState.Downloading && _state.value !is DownloadState.Paused && _state.value !is DownloadState.Interrupted) return; cancelRequested = true; pauseRequested = false; if (_state.value is DownloadState.Paused || _state.value is DownloadState.Interrupted || job == null) finalizeCancel(current) }
    fun cleanupTask() { val current = task ?: return; if (_state.value !is DownloadState.Failed && _state.value !is DownloadState.Cancelled && _state.value !is DownloadState.Paused && _state.value !is DownloadState.Interrupted) return; safeFile("${current.version}.apk.part")?.delete(); clearMetadata(); task = null; _state.value = DownloadState.Idle }
    fun dismissMessage() { if (_state.value is DownloadState.Failed || _state.value is DownloadState.Cancelled) _state.value = DownloadState.Idle }
    fun deleteCompleted() { val completed = _state.value as? DownloadState.Completed ?: return; val actual = storage.findApk(completed.filename); actual?.let { runCatching { storage.delete(it.uri) } }; completed.file?.takeIf(File::isFile)?.delete(); clearMetadata(); task = null; _state.value = DownloadState.Idle }

    private fun launchDownload(downloadTask: Task, resuming: Boolean) { job = scope.launch {
        if (!resuming) _state.value = DownloadState.Preparing
        try {
            val connectivity = connectivityChecker.check(); if (!connectivity.available) error(connectivity.reason ?: "GitHub 暂时无法访问/网络不可用")
            val filename = safeDocumentFilename(downloadTask.version)
            check(storage.canCreatePending(filename, "application/vnd.android.package-archive", PUBLIC_APK_RELATIVE_PATH)) { "公共目录不可用" }
            val privateFile = download(downloadTask)
            if (cancelRequested) { finalizeCancel(downloadTask); return@launch }
            val target = copyToSelectedTree(privateFile, downloadTask)
            val metadata = DownloadTaskMetadata(downloadTask.version, downloadTask.url, downloadTask.isRollback, PersistedDownloadState.COMPLETED, privateFile.length(), downloadTask.release.apkSizeBytes, temporaryName(downloadTask.version), if (target.contentUri == null) privateFile.name else null, System.currentTimeMillis(), target.contentUri?.toString())
            persist(metadata)
            _state.value = DownloadState.Completed(privateFile.takeIf { target.contentUri == null }, downloadTask.version, downloadTask.isRollback, target.filename, target.displayPath, target.contentUri)
            showCompletedNotification(downloadTask.version, downloadTask.isRollback, _state.value as DownloadState.Completed)
        } catch (_: PauseRequested) { if (isCurrentTask(downloadTask) && !cancelRequested) publishPaused(downloadTask) }
        catch (_: CancellationException) { if (isCurrentTask(downloadTask) && cancelRequested) finalizeCancel(downloadTask) else if (isCurrentTask(downloadTask) && pauseRequested) publishPaused(downloadTask) else if (isCurrentTask(downloadTask)) publishInterrupted(downloadTask) }
        catch (exception: Exception) { if (isCurrentTask(downloadTask) && cancelRequested) finalizeCancel(downloadTask) else if (isCurrentTask(downloadTask)) { persistInterrupted(downloadTask, PersistedDownloadState.FAILED); _state.value = DownloadState.Failed(exception.message ?: "下载失败；已保留应用专用备份", downloadTask.version) } }
    } }

    private data class Target(val filename: String, val displayPath: String, val contentUri: Uri?)
    private fun copyToSelectedTree(source: File, downloadTask: Task): Target {
        val filename = safeDocumentFilename(downloadTask.version)
        val uri = storage.createPendingDownload(filename, "application/vnd.android.package-archive", PUBLIC_APK_RELATIVE_PATH)
        try {
            storage.openOutputStream(uri).use { output -> source.inputStream().use { input -> input.copyTo(output) } }
            storage.finish(uri)
        } catch (exception: Exception) {
            runCatching { storage.delete(uri) }
            throw IllegalStateException("APK 写入 Download/anyrecording/apk 失败", exception)
        }
        return Target(filename, PUBLIC_APK_DISPLAY_PATH, uri)
    }
    private fun publishPaused(t: Task) { val p = safeFile(temporaryName(t.version)) ?: return; persistInterrupted(t, PersistedDownloadState.PAUSED); _state.value = DownloadState.Paused(p.length(), t.release.apkSizeBytes, downloadPercent(p.length(), t.release.apkSizeBytes), t.version) }
    private fun publishInterrupted(t: Task) { val p = safeFile(temporaryName(t.version)) ?: return; persistInterrupted(t, PersistedDownloadState.DOWNLOADING_INTERRUPTED); _state.value = DownloadState.Interrupted(p.length(), t.release.apkSizeBytes, downloadPercent(p.length(), t.release.apkSizeBytes), t.version, t.isRollback) }
    private fun persistInterrupted(t: Task, state: PersistedDownloadState) { val p = safeFile(temporaryName(t.version)); persist(DownloadTaskMetadata(t.version, t.url, t.isRollback, state, p?.length() ?: 0L, t.release.apkSizeBytes, temporaryName(t.version), null, System.currentTimeMillis())) }
    private fun isCurrentTask(t: Task) = task?.token == t.token
    private fun finalizeCancel(t: Task) { safeFile(temporaryName(t.version))?.delete(); if (isCurrentTask(t)) { clearMetadata(); task = null; _state.value = DownloadState.Idle } }

    private suspend fun download(t: Task): File {
        val temporary = safeFile(temporaryName(t.version)) ?: error("无效的临时文件名"); val target = safeFile("${t.version}.apk") ?: error("无效的完成文件名")
        var existing = temporary.length(); var connection = openConnection(t.url, existing)
        try { var redirects = 0; while (isRedirectHttpStatus(connection.responseCode)) { if (redirects++ >= MAX_REDIRECTS) error("下载重定向次数超限"); val location = connection.getHeaderField("Location"); if (!isSafeGitHubRedirectUrl(location)) error("下载重定向地址不受信任"); connection.disconnect(); connection = openConnection(location, existing) }; if (!isSuccessfulHttpStatus(connection.responseCode)) error("下载服务器返回 HTTP ${connection.responseCode}"); val resumed = existing > 0L && connection.responseCode == HttpURLConnection.HTTP_PARTIAL; if (!resumed && existing > 0L) { existing = 0L; temporary.delete() }; val length = connection.contentLengthLong.takeIf { it >= 0L }; val total = if (resumed) length?.let { it + existing } ?: t.release.apkSizeBytes else length ?: t.release.apkSizeBytes; var downloaded = existing; connection.inputStream.use { input -> FileOutputStream(temporary, resumed).use { output -> val buffer = ByteArray(16 * 1024); while (true) { if (cancelRequested) throw CancellationException(); if (pauseRequested) throw PauseRequested(); val count = input.read(buffer); if (count < 0) break; output.write(buffer, 0, count); downloaded += count; _state.value = DownloadState.Downloading(downloaded, total, downloadPercent(downloaded, total), t.version) } } }; if (total != null && downloaded != total) error("APK 大小校验失败"); if (downloaded <= 0L) error("APK 文件为空"); if (target.exists()) target.delete(); check(temporary.renameTo(target)) { "无法保存下载文件" }; return target } finally { connection.disconnect() }
    }
    private fun openConnection(url: String, existing: Long) = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 15_000; readTimeout = 30_000; requestMethod = "GET"; instanceFollowRedirects = false; if (existing > 0L) setRequestProperty("Range", "bytes=$existing-") }
    private fun temporaryName(version: String) = "$version.apk.part"
    private fun safeFile(name: String): File? = name.takeIf(DownloadTaskMetadataCodec::isSafeFilename)?.let { File(downloadDirectory, it) }
    private fun restoredRelease(m: DownloadTaskMetadata) = VersionRelease(m.version, "恢复的下载任务", "", null, null, apkUrl = m.url, apkSizeBytes = m.totalBytes)
    private fun persist(m: DownloadTaskMetadata) { preferences.edit().putString(META, DownloadTaskMetadataCodec.encode(m)).commit() }
    private fun clearMetadata() { preferences.edit().remove(META).commit() }

    fun installCompleted(completed: DownloadState.Completed): Boolean {
        val actual = storage.findApk(completed.filename)
        if (actual == null) {
            _state.value = completed.copy(file = null, contentUri = null, available = false)
            return false
        }
        install(actual.uri)
        return true
    }

    fun install(file: File) { if (file.exists()) installUri(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)) }
    fun install(uri: Uri) { installUri(uri) }
    private fun installUri(uri: Uri) { context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)) }
    private fun showCompletedNotification(version: String, rollback: Boolean, completed: DownloadState.Completed) { val manager = context.getSystemService(NotificationManager::class.java); manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT)); val intent = if (completed.contentUri != null) MainActivity.installUpdateIntent(context, completed.contentUri, version) else MainActivity.installUpdateIntent(context, completed.file ?: return, version); val pending = PendingIntent.getActivity(context, NOTIFICATION_ID, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE); val title = if (rollback) "历史版本已下载完成" else "随手记 v$version 已下载完成"; val notification = NotificationCompat.Builder(context, CHANNEL_ID).setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(title).setContentText("点击安装更新").setContentIntent(pending).setAutoCancel(true).build(); if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) manager.notify(NOTIFICATION_ID, notification) }
}
