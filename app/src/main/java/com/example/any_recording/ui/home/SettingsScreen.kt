package com.example.any_recording.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.example.any_recording.BuildConfig
import com.example.any_recording.data.BrowserPreferences
import com.example.any_recording.data.BrowserSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    browserSettings: BrowserSettings,
    onBrowserSettingsChange: (BrowserSettings) -> Unit,
    onOpenBrowser: () -> Unit,
    onFolders: () -> Unit,
    onBackup: () -> Unit,
    onAbout: () -> Unit,
    onNavigateToNotes: () -> Unit,
    onNavigateToFavorites: () -> Unit,
    onNavigateToTodo: () -> Unit,
    onNavigateToBrowser: () -> Unit,
    favoriteColor: String,
    pinnedColor: String,
    onFavoriteColorChange: (String) -> Unit,
    onPinnedColorChange: (String) -> Unit
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("设置") }) },
        bottomBar = {
            AppNavigationBar(
                selected = AppSection.Settings,
                onNotes = onNavigateToNotes,
                onFavorites = onNavigateToFavorites,
                onTodo = onNavigateToTodo,
                browserEnabled = browserSettings.enabled,
                onBrowser = onNavigateToBrowser,
                onSettings = {}
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier.fillMaxSize().padding(paddingValues).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsSectionTitle("整理")
            SettingsNavigationCard(onClick = onFolders)
            SettingsBackupCard(onClick = onBackup)
            SettingsSectionTitle("可选浏览器")
            BrowserSettingsCard(browserSettings, onBrowserSettingsChange, onOpenBrowser)
            SettingsSectionTitle("便签外观")
            RecordStateColorsCard(favoriteColor, pinnedColor, onFavoriteColorChange, onPinnedColorChange)
            SettingsSectionTitle("应用信息")
            SettingsInformationCard(onAbout = onAbout)
        }
    }
}

@Composable
private fun BrowserSettingsCard(settings: BrowserSettings, onSettingsChange: (BrowserSettings) -> Unit, onOpenBrowser: () -> Unit) {
    var url by rememberSaveable(settings.url) { mutableStateOf(settings.url) }
    val validUrl = BrowserPreferences.isValidUrl(url)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 4.dp)) {
            ListItem(
                headlineContent = { Text("应用内浏览器") },
                supportingContent = { Text("仅加载您确认的 HTTP/HTTPS 地址") },
                leadingContent = { Icon(Icons.Default.Language, "应用内浏览器") },
                trailingContent = { Switch(checked = settings.enabled, onCheckedChange = { enabled -> if (!enabled || validUrl) onSettingsChange(BrowserSettings(enabled, url.trim())) }) }
            )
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onSettingsChange(BrowserSettings(settings.enabled, url.trim())) },
                    enabled = validUrl,
                    shape = RoundedCornerShape(20.dp)
                ) { Text("保存网址") }
                if (settings.enabled) {
                    Button(onClick = onOpenBrowser, shape = RoundedCornerShape(20.dp)) { Text("打开浏览器") }
                }
            }
        }
    }
}

@Composable
private fun RecordStateColorsCard(
    favoriteColor: String,
    pinnedColor: String,
    onFavoriteColorChange: (String) -> Unit,
    onPinnedColorChange: (String) -> Unit
) {
    var favoriteText by rememberSaveable(favoriteColor) { mutableStateOf(favoriteColor) }
    var pinnedText by rememberSaveable(pinnedColor) { mutableStateOf(pinnedColor) }
    val favoriteValid = com.example.any_recording.ui.theme.isValidCustomBackgroundColor(favoriteText)
    val pinnedValid = com.example.any_recording.ui.theme.isValidCustomBackgroundColor(pinnedText)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = favoriteText,
                onValueChange = { favoriteText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("收藏便签背景色") },
                supportingText = { Text("输入 HEX 色值，例如 #FFF0BF") },
                isError = favoriteText.isNotBlank() && !favoriteValid,
                singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(10.dp)).background(if (favoriteValid) androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(favoriteText)) else MaterialTheme.colorScheme.surfaceVariant))
                OutlinedButton(onClick = { onFavoriteColorChange(favoriteText.trim().uppercase()) }, enabled = favoriteValid, shape = RoundedCornerShape(20.dp)) { Text("保存收藏色") }
            }
            OutlinedTextField(
                value = pinnedText,
                onValueChange = { pinnedText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("置顶便签背景色") },
                supportingText = { Text("输入 HEX 色值，例如 #D7E8FF") },
                isError = pinnedText.isNotBlank() && !pinnedValid,
                singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(10.dp)).background(if (pinnedValid) androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(pinnedText)) else MaterialTheme.colorScheme.surfaceVariant))
                OutlinedButton(onClick = { onPinnedColorChange(pinnedText.trim().uppercase()) }, enabled = pinnedValid, shape = RoundedCornerShape(20.dp)) { Text("保存置顶色") }
            }
            Text("置顶颜色优先于收藏颜色；均未启用时使用便签自身颜色。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SettingsNavigationCard(onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        ListItem(headlineContent = { Text("管理文件夹") }, supportingContent = { Text("创建、重命名或整理便签文件夹") }, leadingContent = { Icon(Icons.Default.Folder, "管理文件夹") }, trailingContent = { Icon(Icons.Default.ChevronRight, "打开文件夹管理") })
    }
}

@Composable
private fun SettingsBackupCard(onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        ListItem(headlineContent = { Text("备份与恢复") }, supportingContent = { Text("创建加密或明文 JSON 本地备份，或恢复备份文件") }, leadingContent = { Icon(Icons.Default.Backup, "备份与恢复") }, trailingContent = { Icon(Icons.Default.ChevronRight, "打开备份与恢复") })
    }
}

@Composable
private fun SettingsInformationCard(onAbout: () -> Unit) {
    Card(
        onClick = onAbout,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column {
            ListItem(headlineContent = { Text("本机存储与隐私") }, supportingContent = { Text("便签仅保存在本机；不提供云同步、广告、统计或第三方上传。") }, leadingContent = { Icon(Icons.Default.Lock, "本机存储与隐私") })
            ListItem(headlineContent = { Text("关于") }, supportingContent = { Text("版本 ${BuildConfig.VERSION_NAME}") }, leadingContent = { Icon(Icons.Default.Info, "关于随手记") }, trailingContent = { Icon(Icons.Default.ChevronRight, "打开关于") })
        }
    }
}
