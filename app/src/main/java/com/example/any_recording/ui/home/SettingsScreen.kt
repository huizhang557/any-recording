package com.example.any_recording.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth


import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import com.example.any_recording.ui.common.AppIconButton

import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.any_recording.BuildConfig
import com.example.any_recording.data.BrowserPreferences
import com.example.any_recording.data.BrowserSettings
import com.example.any_recording.data.FolderSwipeDirection
import com.example.any_recording.data.QrImportLimitPreferences
import com.example.any_recording.data.VersionCheckState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    browserSettings: BrowserSettings,
    onBrowserSettingsChange: (BrowserSettings) -> Unit,
    onOpenBrowser: () -> Unit,
    onFolders: () -> Unit,
    onBackup: () -> Unit,
    onAbout: () -> Unit,
    onVersionUpdates: () -> Unit,
    onOpenReminderDiagnostics: () -> Unit,
    folderSwipeDirection: FolderSwipeDirection = FolderSwipeDirection.LEFT_TO_NEXT,
    onFolderSwipeDirectionChange: (FolderSwipeDirection) -> Unit = {},
    onNavigateToNotes: () -> Unit,
    onNavigateToFavorites: () -> Unit,
    onNavigateToTodo: () -> Unit,
    onNavigateToBilling: () -> Unit,
    onNavigateToBrowser: () -> Unit,
    favoriteColor: String,
    pinnedColor: String,
    onFavoriteColorChange: (String) -> Unit,
    onPinnedColorChange: (String) -> Unit,
    regularColor: String = "#FFF5F5F5",
    onRegularColorChange: (String) -> Unit = {},
    appBackgroundColor: String = "#FFFFFBFE",
    onAppBackgroundColorChange: (String) -> Unit = {},
    onResetAppBackgroundColor: () -> Unit = {},
    onResetNoteBackgroundColors: () -> Unit = {},
    eyeComfortEnabled: Boolean = false,
    eyeComfortStrength: Float = 0.35f,
    onEyeComfortEnabledChange: (Boolean) -> Unit = {},
    onEyeComfortStrengthChange: (Float) -> Unit = {},
    qrDefaultMaxImports: Int = QrImportLimitPreferences.DEFAULT_MAX_IMPORTS,
    onQrDefaultMaxImportsChange: (Int) -> Unit = {},
    versionCheckState: VersionCheckState = VersionCheckState.Idle,
    onRetryVersionCheck: () -> Unit = {},
    onOpenUpdateDetails: () -> Unit = {}
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("设置") }) },
        bottomBar = {
            AppNavigationBar(
                selected = AppSection.Notes,
                onNotes = onNavigateToNotes,
                onFavorites = onNavigateToFavorites,
                onTodo = onNavigateToTodo,
                onBilling = onNavigateToBilling,
                browserEnabled = browserSettings.enabled,
                onBrowser = onNavigateToBrowser
            )
        }
    ) { paddingValues ->
            val settingsScrollState = rememberScrollState()
            Box(Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(start = 16.dp, end = 24.dp)
                        .verticalScroll(settingsScrollState)
                        .testTag("settings_content"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsSectionTitle("文件夹与数据迁移")
                    SettingsNavigationCard(onClick = onFolders)
                    SettingsBackupCard(onClick = onBackup)
                    SettingsSectionTitle("提醒与通知")
                    ReminderDiagnosticsCard(onClick = onOpenReminderDiagnostics)
                    FolderSwipeSettingsCard(folderSwipeDirection, onFolderSwipeDirectionChange)
                    SettingsSectionTitle("浏览器设置")
                    BrowserSettingsCard(browserSettings, onBrowserSettingsChange, onOpenBrowser)
                    SettingsTitleRow("主题背景色", onReset = onResetAppBackgroundColor)
                    AppBackgroundColorCard(appBackgroundColor, onAppBackgroundColorChange)
                    SettingsTitleRow("便签背景色", onReset = onResetNoteBackgroundColors)
                    RecordStateColorsCard(favoriteColor, pinnedColor, regularColor, onFavoriteColorChange, onPinnedColorChange, onRegularColorChange)
                    SettingsSectionTitle("护眼设置")
                    EyeComfortSettingsCard(
                        enabled = eyeComfortEnabled,
                        strength = eyeComfortStrength,
                        onEnabledChange = onEyeComfortEnabledChange,
                        onStrengthChange = onEyeComfortStrengthChange
                    )
                    SettingsSectionTitle("二维码导入限制")
                    QrImportLimitCard(qrDefaultMaxImports, onQrDefaultMaxImportsChange)
                    SettingsSectionTitle("应用信息")
                    VersionCheckCard(versionCheckState, onRetryVersionCheck, onOpenUpdateDetails)
                    SettingsInformationCard(onAbout = onAbout, onVersionUpdates = onVersionUpdates)
                }
                if (settingsScrollState.maxValue > 0) {
                    Canvas(
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(4.dp).padding(vertical = 12.dp)
                    ) {
                        val trackHeight = size.height
                        val thumbHeight = (trackHeight * size.height / (settingsScrollState.maxValue + trackHeight)).coerceAtLeast(28.dp.toPx())
                        val travel = (trackHeight - thumbHeight).coerceAtLeast(0f)
                        val top = travel * settingsScrollState.value / settingsScrollState.maxValue.coerceAtLeast(1)
                        drawRoundRect(
                            color = androidx.compose.ui.graphics.Color(0x7765558F),
                            topLeft = androidx.compose.ui.geometry.Offset(0f, top),
                            size = androidx.compose.ui.geometry.Size(size.width, thumbHeight),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width / 2f)
                        )
                    }
                }
            }
    }
}

@Composable
private fun BrowserSettingsCard(settings: BrowserSettings, onSettingsChange: (BrowserSettings) -> Unit, onOpenBrowser: () -> Unit) {
    var url by rememberSaveable(settings.url) { mutableStateOf(settings.url) }
    val validUrl = BrowserPreferences.isValidUrl(url)
    Card(
        modifier = Modifier.fillMaxWidth().testTag("settings_browser_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(vertical = 4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("应用内浏览器", style = MaterialTheme.typography.bodyLarge)
                    Text("仅加载您确认的 HTTP/HTTPS 地址", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box(
                    modifier = Modifier.width(56.dp),
                    contentAlignment = androidx.compose.ui.Alignment.CenterEnd
                ) {
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = { enabled ->
                            if (!enabled || validUrl) onSettingsChange(BrowserSettings(enabled, url.trim()))
                        }
                    )
                }
            }
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                label = { Text("起始网址") },
                supportingText = { Text("仅允许 http:// 或 https:// 地址") },
                isError = url.isNotBlank() && !validUrl,
                singleLine = true
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = { onSettingsChange(BrowserSettings(settings.enabled, url.trim())) }, enabled = validUrl, shape = RoundedCornerShape(20.dp)) { Text("保存网址") }
                if (settings.enabled) Button(onClick = onOpenBrowser, shape = RoundedCornerShape(20.dp)) { Text("打开浏览器") }
            }
        }
    }
}

@Composable
private fun AppBackgroundColorCard(currentColor: String, onColorChange: (String) -> Unit) {
    var colorText by rememberSaveable(currentColor) { mutableStateOf(currentColor) }
    var pickerOpen by remember { mutableStateOf(false) }
    val valid = com.example.any_recording.ui.theme.isValidCustomBackgroundColor(colorText)
    Card(Modifier.fillMaxWidth().testTag("app_background_color_card"), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("设置整个应用的页面背景色。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(value = colorText, onValueChange = { colorText = it }, modifier = Modifier.fillMaxWidth().testTag("app_background_color_input"), label = { Text("自定义背景色") }, supportingText = { Text("输入 HEX 色值，例如 #FFF8E7") }, isError = colorText.isNotBlank() && !valid, singleLine = true, trailingIcon = { AppIconButton(onClick = { pickerOpen = true }) { Icon(Icons.Default.Palette, "打开主背景色调色盘") } })
            OutlinedButton(onClick = { onColorChange(colorText.trim().uppercase()) }, enabled = valid) { Text("保存主图背景色") }
        }
    }
    if (pickerOpen) ColorPickerDialog(colorText, { pickerOpen = false }) { selected -> colorText = selected; pickerOpen = false; onColorChange(selected) }
}

@Composable
private fun RecordStateColorsCard(favoriteColor: String, pinnedColor: String, regularColor: String, onFavoriteColorChange: (String) -> Unit, onPinnedColorChange: (String) -> Unit, onRegularColorChange: (String) -> Unit) {
    var favoriteText by rememberSaveable(favoriteColor) { mutableStateOf(favoriteColor) }
    var pinnedText by rememberSaveable(pinnedColor) { mutableStateOf(pinnedColor) }
    var regularText by rememberSaveable(regularColor) { mutableStateOf(regularColor) }
    var pickerTarget by remember { mutableStateOf<String?>(null) }
    Card(Modifier.fillMaxWidth().testTag("record_state_colors_card"), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ColorInput("收藏便签背景色", favoriteText, { favoriteText = it }, { pickerTarget = "favorite" }, { onFavoriteColorChange(it) }, "favorite_color_input")
            ColorInput("置顶便签背景色", pinnedText, { pinnedText = it }, { pickerTarget = "pinned" }, { onPinnedColorChange(it) }, "pinned_color_input")
            ColorInput("普通便签背景色", regularText, { regularText = it }, { pickerTarget = "regular" }, { onRegularColorChange(it) }, "regular_color_input")
        }
    }
    pickerTarget?.let { target ->
        val initial = when (target) { "favorite" -> favoriteText; "pinned" -> pinnedText; else -> regularText }
        ColorPickerDialog(initial, { pickerTarget = null }) { selected ->
            when (target) { "favorite" -> { favoriteText = selected; onFavoriteColorChange(selected) }; "pinned" -> { pinnedText = selected; onPinnedColorChange(selected) }; else -> { regularText = selected; onRegularColorChange(selected) } }
            pickerTarget = null
        }
    }
}

@Composable
private fun ColorInput(label: String, value: String, onValueChange: (String) -> Unit, onOpenPicker: () -> Unit, onCommit: (String) -> Unit, tag: String) {
    val valid = com.example.any_recording.ui.theme.isValidCustomBackgroundColor(value)
    OutlinedTextField(value = value, onValueChange = onValueChange, modifier = Modifier.fillMaxWidth().testTag(tag), label = { Text(label) }, supportingText = { Text("输入 HEX 色值，例如 #FFF0BF") }, isError = value.isNotBlank() && !valid, singleLine = true, trailingIcon = { AppIconButton(onClick = onOpenPicker) { Icon(Icons.Default.Palette, "打开${label}调色盘") } })
    OutlinedButton(onClick = { onCommit(value.trim().uppercase()) }, enabled = valid) { Text("保存") }
}

@Composable
private fun SettingsTitleRow(title: String, onReset: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        AppIconButton(onClick = onReset) { Icon(Icons.Default.RestartAlt, "恢复${title}默认颜色") }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SettingsNavigationCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        ListItem(headlineContent = { Text("管理文件夹") }, supportingContent = { Text("创建、重命名或整理便签文件夹") }, leadingContent = { Icon(Icons.Default.Folder, "管理文件夹") }, trailingContent = { Icon(Icons.Default.ChevronRight, "打开文件夹管理") })
    }
}

@Composable
private fun SettingsBackupCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        ListItem(headlineContent = { Text("备份与恢复") }, supportingContent = { Text("创建加密或明文 JSON 本地备份，或恢复备份文件") }, leadingContent = { Icon(Icons.Default.Backup, "备份与恢复") }, trailingContent = { Icon(Icons.Default.ChevronRight, "打开备份与恢复") })
    }
}

@Composable
private fun ReminderDiagnosticsCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag("settings_reminder_diagnostics_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        ListItem(
            headlineContent = { Text("提醒与通知") },
            supportingContent = { Text("检查通知权限、通知渠道与本地提醒安排") },
            leadingContent = { Icon(Icons.Default.Info, "提醒与通知") },
            trailingContent = { Icon(Icons.Default.ChevronRight, "打开提醒与通知") }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolderSwipeSettingsCard(direction: FolderSwipeDirection, onChange: (FolderSwipeDirection) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val label = if (direction == FolderSwipeDirection.LEFT_TO_PREVIOUS) "左滑上一个" else "左滑下一个"
    Card(Modifier.fillMaxWidth().testTag("folder_swipe_settings_card"), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("手势滑动设置", style = MaterialTheme.typography.bodyLarge)
            Text("设置便签和收藏页面左右滑动时的文件夹切换方向", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.material3.ExposedDropdownMenuBox(expanded, { expanded = !expanded }) {
                OutlinedTextField(label, {}, Modifier.menuAnchor().fillMaxWidth(), readOnly = true, label = { Text("左滑行为") }, trailingIcon = { androidx.compose.material3.ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.exposedDropdownSize()
                ) {
                    FolderSwipeDirection.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(if (option == FolderSwipeDirection.LEFT_TO_PREVIOUS) "左滑上一个" else "左滑下一个") },
                            onClick = { onChange(option); expanded = false },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EyeComfortSettingsCard(
    enabled: Boolean,
    strength: Float,
    onEnabledChange: (Boolean) -> Unit,
    onStrengthChange: (Float) -> Unit
) {
    val safeStrength = strength.coerceIn(0f, 1f)
    Card(
        modifier = Modifier.fillMaxWidth().testTag("eye_comfort_settings_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("启用护眼模式", style = MaterialTheme.typography.bodyLarge)
                    Text("仅调整应用背景和表面暖色，不处理图片或系统显示。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = enabled, onCheckedChange = onEnabledChange)
            }
            Text("护眼强度 ${(safeStrength * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
            EyeComfortSlider(
                value = safeStrength,
                enabled = enabled,
                onValueChange = onStrengthChange,
                modifier = Modifier.fillMaxWidth().testTag("eye_comfort_strength_slider"),
            )
        }
    }
}

@Composable
private fun EyeComfortSlider(value: Float, enabled: Boolean, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
    val activeColor = MaterialTheme.colorScheme.primary
    val disabledColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    Canvas(
        modifier = modifier.height(32.dp)
            .pointerInput(enabled) {
                detectTapGestures { position ->
                    if (enabled) onValueChange((position.x / size.width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(enabled) {
                detectHorizontalDragGestures { change, _ ->
                    if (enabled) {
                        change.consume()
                        onValueChange((change.position.x / size.width).coerceIn(0f, 1f))
                    }
                }
            },
    ) {
        val y = size.height / 2f
        val start = 8.dp.toPx()
        val end = size.width - start
        val thumbX = start + (end - start) * value
        drawLine(trackColor, Offset(start, y), Offset(end, y), 4.dp.toPx(), StrokeCap.Round)
        drawLine(activeColor, Offset(start, y), Offset(thumbX, y), 4.dp.toPx(), StrokeCap.Round)
        drawCircle(if (enabled) activeColor else disabledColor, 10.dp.toPx(), Offset(thumbX, y))
    }
}

@Composable
private fun QrImportLimitCard(defaultMaxImports: Int, onDefaultMaxImportsChange: (Int) -> Unit) {
    var selectedMaxImports by rememberSaveable { mutableStateOf(defaultMaxImports.coerceIn(QrImportLimitPreferences.MIN_IMPORTS, QrImportLimitPreferences.MAX_IMPORTS)) }
    LaunchedEffect(defaultMaxImports) {
        selectedMaxImports = defaultMaxImports.coerceIn(QrImportLimitPreferences.MIN_IMPORTS, QrImportLimitPreferences.MAX_IMPORTS)
    }
    val update = { value: Int ->
        val safeValue = value.coerceIn(QrImportLimitPreferences.MIN_IMPORTS, QrImportLimitPreferences.MAX_IMPORTS)
        selectedMaxImports = safeValue
        onDefaultMaxImportsChange(safeValue)
    }
    Card(
        modifier = Modifier.fillMaxWidth().testTag("qr_import_limit_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("默认最大导入次数：$selectedMaxImports 次", style = MaterialTheme.typography.bodyLarge)
            Text("新生成的二维码会写入此次数。限制仅在每台接收设备本机防重复导入；复制二维码到其他设备后，计数无法同步，也不能作为跨设备全局次数限制。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                FilledTonalIconButton(
                    onClick = { update(selectedMaxImports - 1) },
                    enabled = selectedMaxImports > QrImportLimitPreferences.MIN_IMPORTS,
                    modifier = Modifier.size(48.dp)
                ) { Icon(Icons.Default.Remove, "减少二维码最大导入次数") }
                Text("$selectedMaxImports 次", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)).padding(horizontal = 18.dp, vertical = 10.dp))
                FilledTonalIconButton(
                    onClick = { update(selectedMaxImports + 1) },
                    enabled = selectedMaxImports < QrImportLimitPreferences.MAX_IMPORTS,
                    modifier = Modifier.size(48.dp)
                ) { Icon(Icons.Default.Add, "增加二维码最大导入次数") }
            }
        }
    }
}

@Composable
private fun VersionCheckCard(
    state: VersionCheckState,
    onRetry: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val (text, clickable, action) = when (state) {
        VersionCheckState.Idle -> Triple("版本检查尚未开始", false, {})
        VersionCheckState.Checking -> Triple("正在检查最新版本…", false, {})
        is VersionCheckState.Available -> Triple("当前版本 ${state.currentVersion} · 发现新版本 ${state.release.latestVersion}（点击查看更新内容）", true, onOpenDetails)
        is VersionCheckState.UpToDate -> Triple("当前版本 ${state.currentVersion}，已是最新版本", false, {})
        is VersionCheckState.Failed -> Triple("暂时无法检查更新 · 点击重试", true, onRetry)
    }
    Card(
        onClick = action,
        enabled = clickable,
        modifier = Modifier.fillMaxWidth().testTag("version_check_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Text(text, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), style = MaterialTheme.typography.bodySmall, color = if (state is VersionCheckState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsInformationCard(onAbout: () -> Unit, onVersionUpdates: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("settings_information_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column {
            ListItem(headlineContent = { Text("本机存储与隐私") }, supportingContent = { Text("便签仅保存在本机；不提供云同步、广告、统计或第三方上传。") }, leadingContent = { Icon(Icons.Default.Lock, "本机存储与隐私") })
            ListItem(headlineContent = { Text("版本更新和回滚") }, supportingContent = { Text("查看已发布版本、下载 APK 或了解安全回滚流程") }, leadingContent = { Icon(Icons.Default.RestartAlt, "版本更新和回滚") }, trailingContent = { Icon(Icons.Default.ChevronRight, "打开版本更新和回滚") }, modifier = Modifier.clickable(onClick = onVersionUpdates))
            ListItem(headlineContent = { Text("关于") }, supportingContent = { Text("版本 ${BuildConfig.VERSION_NAME}") }, leadingContent = { Icon(Icons.Default.Info, "关于随手记") }, trailingContent = { Icon(Icons.Default.ChevronRight, "打开关于") }, modifier = Modifier.clickable(onClick = onAbout))
        }
    }
}
