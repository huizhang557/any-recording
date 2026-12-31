package com.example.any_recording.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.any_recording.data.*
import com.example.any_recording.ui.common.AppIconButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionUpdateHistoryScreen(currentVersion: String, onBack: () -> Unit, onDownload: (VersionRelease, Boolean) -> Unit, onInstall: (DownloadState.Completed) -> Unit, onOpenApkDirectory: () -> Unit = {}, downloadState: DownloadState = DownloadState.Idle, onPause: () -> Unit = {}, onResume: () -> Unit = {}, onCancel: () -> Unit = {}, onCleanup: () -> Unit = {}, onDismissMessage: () -> Unit = {}, onDelete: () -> Unit = {}, apkLocation: String = "需要授权 Download", onChooseApkLocation: () -> Unit = {}, onRefreshDownloadState: () -> Unit = {}) {
    var releases by remember { mutableStateOf<List<VersionRelease>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf<Confirmation?>(null) }
    var connectivity by remember { mutableStateOf<ConnectivityState>(ConnectivityState.Idle) }
    var copied by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope(); val clipboard = LocalClipboardManager.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) onRefreshDownloadState() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    suspend fun test() { connectivity = ConnectivityState.Testing; val result = VersionConnectivityChecker().check(); connectivity = if (result.available) ConnectivityState.Available(result.latencyMs) else ConnectivityState.Unavailable(result.reason ?: "GitHub 暂时无法访问/网络不可用", result.latencyMs) }
    LaunchedEffect(Unit) { test(); runCatching { withContext(Dispatchers.IO) { VersionUpdateRepository().fetchReleases().releases } }.onSuccess { releases = it; if (selected == null) selected = it.firstOrNull()?.latestVersion }.onFailure { error = it.message ?: "暂时无法获取版本列表" } }
    val release = releases.firstOrNull { it.latestVersion == selected } ?: releases.firstOrNull(); val current = AppVersion.parse(currentVersion); val selectedVersion = release?.let { AppVersion.parse(it.latestVersion) }; val isCurrent = release != null && selectedVersion == current; val isNewer = release != null && current != null && selectedVersion != null && selectedVersion > current; val isHistory = release != null && !isCurrent && !isNewer
    val start: () -> Unit = { release?.let { if (connectivity is ConnectivityState.Available) onDownload(it, isHistory) else confirmation = Confirmation("无法开始下载", "GitHub 暂时无法访问/网络不可用，请重新测试网络后再试。") {} } }
    Scaffold(topBar = { TopAppBar(title = { Text("版本更新和回滚") }, navigationIcon = { AppIconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } }) }) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("当前版本 v$currentVersion · ${if (isNewer) "发现新版本" else "已是最新"}", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            NetworkCard(connectivity) { scope.launch { test() } }
            if (connectivity is ConnectivityState.Unavailable || connectivity is ConnectivityState.Idle) preferredDownloadUrl(release?.apkUrl, release?.htmlUrl, "https://github.com/huizhang557/any-recording/releases/latest")?.let { address -> DownloadAddressCard(address) { clipboard.setText(AnnotatedString(address)); copied = true } }
            if (copied) Text("下载地址已复制", color = MaterialTheme.colorScheme.primary)
            release?.let { selectedRelease -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Box(Modifier.weight(1f)) { OutlinedButton({ expanded = true }, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small) { Text(versionLabel(selectedRelease, currentVersion), Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis) }; DropdownMenu(expanded, { expanded = false }, modifier = Modifier.fillMaxWidth()) { releases.take(5).forEach { option -> DropdownMenuItem({ Text(versionLabel(option, currentVersion), maxLines = 1, softWrap = false) }, { selected = option.latestVersion; expanded = false }) } } }; Button(start, enabled = !isCurrent && selectedRelease.apkUrl != null && downloadState !is DownloadState.Preparing && downloadState !is DownloadState.Downloading, shape = MaterialTheme.shapes.small) { Text(if (isNewer) "更新" else "下载") } } }
            DownloadCard(downloadState, onPause, onResume, onCancel, onCleanup, onDismissMessage, onDelete, onInstall, onOpenApkDirectory, start) { confirmation = it }
            Card(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("APK 保存位置", style = MaterialTheme.typography.bodyMedium); Row(verticalAlignment = Alignment.CenterVertically) { Text(apkLocation, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)); IconButton(onClick = onChooseApkLocation) { Icon(Icons.Default.Folder, contentDescription = "打开 APK 目录") } } } } }
            release?.let { ReleaseBodyCard(it) }; error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
    confirmation?.let { request -> AlertDialog(onDismissRequest = { confirmation = null }, title = { Text(request.title) }, text = { Text(request.message) }, confirmButton = { TextButton({ confirmation = null; request.action() }) { Text("确认") } }, dismissButton = { TextButton({ confirmation = null }) { Text("取消") } }) }
}

@Composable private fun NetworkCard(state: ConnectivityState, onRetry: () -> Unit) { Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("网络连接", style = MaterialTheme.typography.titleSmall); Text(when (state) { ConnectivityState.Idle -> "未测试"; ConnectivityState.Testing -> "测试中…"; is ConnectivityState.Available -> "GitHub 可用 · ${state.latencyMs} ms"; is ConnectivityState.Unavailable -> "GitHub 不可用 · ${state.reason}" }) }; if (state is ConnectivityState.Testing) CircularProgressIndicator(Modifier.size(20.dp)) else IconButton(onRetry) { Icon(Icons.Default.Refresh, "重新测试网络") } } } }
@Composable private fun DownloadAddressCard(address: String, onCopy: () -> Unit) { Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) { Text(address, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall); IconButton(onCopy) { Icon(Icons.Default.ContentCopy, "复制下载地址") } } } }
@Composable private fun ReleaseBodyCard(release: VersionRelease) { val scrollbarColor = MaterialTheme.colorScheme.primary; Card(Modifier.fillMaxWidth().height(260.dp)) { val scroll = rememberScrollState(); Box(Modifier.fillMaxSize().padding(12.dp)) { Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(end = 8.dp)) { Text("v${release.latestVersion} 更新内容", style = MaterialTheme.typography.titleSmall); Text(release.body.ifBlank { "此版本未填写更新说明。" }) }; if (scroll.maxValue > 0) Canvas(Modifier.align(Alignment.CenterEnd).width(3.dp).fillMaxHeight()) { drawRoundRect(Color.LightGray, cornerRadius = CornerRadius(2f, 2f)); val fraction = size.height / (size.height + scroll.maxValue); val top = scroll.value.toFloat() / scroll.maxValue * (size.height - size.height * fraction); drawRoundRect(scrollbarColor, Offset(0f, top), Size(size.width, size.height * fraction), CornerRadius(2f, 2f)) } } } }
private data class Confirmation(val title: String, val message: String, val action: () -> Unit)
@Composable private fun DownloadCard(state: DownloadState, onPause: () -> Unit, onResume: () -> Unit, onCancel: () -> Unit, onCleanup: () -> Unit, onDismiss: () -> Unit, onDelete: () -> Unit, onInstall: (DownloadState.Completed) -> Unit, onOpenDirectory: () -> Unit, onStart: () -> Unit, request: (Confirmation) -> Unit) {
    if (state is DownloadState.Idle) return
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(when (state) { DownloadState.Preparing -> "准备下载…"; is DownloadState.Downloading -> "正在下载 v${state.version}"; is DownloadState.Paused -> "已暂停 v${state.version}"; is DownloadState.Interrupted -> "上次下载中断，可继续 · v${state.version}"; is DownloadState.Completed -> "APK 已保存 · v${state.version}"; is DownloadState.Failed -> "下载失败"; is DownloadState.Cancelled -> "下载已取消"; DownloadState.Idle -> "" }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        when (state) { is DownloadState.Downloading, is DownloadState.Paused, is DownloadState.Interrupted -> { val downloaded = when (state) { is DownloadState.Downloading -> state.downloaded; is DownloadState.Paused -> state.downloaded; is DownloadState.Interrupted -> state.downloaded; else -> 0L }; val total = when (state) { is DownloadState.Downloading -> state.total; is DownloadState.Paused -> state.total; is DownloadState.Interrupted -> state.total; else -> null }; val percent = when (state) { is DownloadState.Downloading -> state.percent; is DownloadState.Paused -> state.percent; is DownloadState.Interrupted -> state.percent; else -> null }; LinearProgressIndicator(progress = { (percent ?: 0) / 100f }, modifier = Modifier.fillMaxWidth()); Text("${formatBytes(downloaded)} / ${total?.let(::formatBytes) ?: "未知"} · ${percent?.let { "$it%" } ?: "计算中"}", style = MaterialTheme.typography.bodySmall) }; is DownloadState.Completed -> if (state.available) { Text(state.filename, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis); Row(verticalAlignment = Alignment.CenterVertically) { Text("位置：${state.displayPath}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); IconButton(onOpenDirectory) { Icon(Icons.Default.FolderOpen, "打开目录") } } } else { Text("已下载文件不存在，可能已被系统或文件管理器删除。请重试下载。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }; is DownloadState.Failed -> Text(state.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error); else -> Unit }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { when (state) { is DownloadState.Downloading -> { ActionSlot(Icons.Default.Delete, "取消", onClick = { request(Confirmation("取消下载", "取消后会删除临时文件。", onCancel)) }); ActionSlot(Icons.Default.Pause, "暂停", onClick = onPause); ActionSlot(Icons.Default.Refresh, "重试", onClick = { request(Confirmation("重新下载", "将重新开始该任务。", onStart)) }) }; is DownloadState.Paused, is DownloadState.Interrupted -> { ActionSlot(Icons.Default.Delete, "取消", onClick = { request(Confirmation("取消下载", "取消后会删除临时文件。", onCancel)) }); ActionSlot(Icons.Default.PlayArrow, "继续", onClick = onResume); ActionSlot(Icons.Default.Refresh, "重试", onClick = { request(Confirmation("重新下载", "将重新开始该任务。", onStart)) }) }; DownloadState.Preparing -> { ActionSlot(Icons.Default.Delete, "取消", onClick = { request(Confirmation("取消下载", "取消后会删除临时文件。", onCancel)) }); ActionSlot(Icons.Default.PlayArrow, "开始", onClick = onStart); ActionSlot(Icons.Default.Refresh, "重试", onClick = { request(Confirmation("重新下载", "将重新开始该任务。", onStart)) }) }; is DownloadState.Completed -> { ActionSlotEnabled(Icons.Default.Delete, "删除", state.available, onClick = { request(Confirmation("删除已下载文件", "删除后需要重新下载。", onDelete)) }); ActionSlotEnabled(Icons.Default.SystemUpdate, "安装", state.available, onClick = { request(Confirmation("安装更新", "将交给系统安装器处理。") { onInstall(state) }) }); ActionSlot(Icons.Default.Refresh, "重试", onClick = { request(Confirmation("重新下载", "将重新开始该任务。", onStart)) }) }; is DownloadState.Failed, is DownloadState.Cancelled -> { ActionSlot(Icons.Default.DeleteSweep, "清理", onClick = onCleanup); ActionSlot(Icons.Default.Refresh, "重试", onClick = { request(Confirmation("重新下载", "将重新开始该任务。", onStart)) }); ActionSlot(Icons.Default.Close, "关闭", onClick = onDismiss) }; else -> Spacer(Modifier.width(1.dp)) } }
    } }
}
@Composable private fun ActionSlot(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) { TextButton(onClick = onClick) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(icon, label); Text(label, style = MaterialTheme.typography.labelSmall) } } }
@Composable private fun ActionSlotEnabled(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) { TextButton(onClick = onClick, enabled = enabled) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(icon, label); Text(label, style = MaterialTheme.typography.labelSmall) } } }
private fun versionLabel(release: VersionRelease, currentVersion: String): String { val current = AppVersion.parse(currentVersion); val version = AppVersion.parse(release.latestVersion); val suffix = when { version == current -> "当前"; current != null && version != null && version > current -> "最新"; else -> "历史" }; return "v${release.latestVersion} · ${release.apkSizeBytes?.let(::formatBytes) ?: "未知大小"} · $suffix" }
private fun formatBytes(bytes: Long): String = when { bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / 1024f / 1024f); bytes >= 1024 -> "%.1f KB".format(bytes / 1024f); else -> "$bytes B" }
