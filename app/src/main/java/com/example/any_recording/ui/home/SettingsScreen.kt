package com.example.any_recording.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.any_recording.BuildConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onFolders: () -> Unit,
    onBackup: () -> Unit,
    onAbout: () -> Unit,
    onNavigateToNotes: () -> Unit,
    onNavigateToFavorites: () -> Unit,
    onNavigateToTodo: () -> Unit
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("设置") }) },
        bottomBar = {
            AppNavigationBar(
                selected = AppSection.Settings,
                onNotes = onNavigateToNotes,
                onFavorites = onNavigateToFavorites,
                onTodo = onNavigateToTodo,
                onSettings = {}
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsSectionTitle("整理")
            SettingsNavigationCard(onClick = onFolders)
            SettingsBackupCard(onClick = onBackup)
            SettingsSectionTitle("应用信息")
            SettingsInformationCard(onAbout = onAbout)
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SettingsNavigationCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        ListItem(
            headlineContent = { Text("管理文件夹") },
            supportingContent = { Text("创建、重命名或整理便签文件夹") },
            leadingContent = {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = "管理文件夹"
                )
            },
            trailingContent = {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "打开文件夹管理"
                )
            }
        )
    }
}

@Composable
private fun SettingsBackupCard(onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        ListItem(headlineContent = { Text("备份与恢复") }, supportingContent = { Text("创建加密本地备份或恢复备份文件") }, leadingContent = { Icon(Icons.Default.Backup, "备份与恢复") }, trailingContent = { Icon(Icons.Default.ChevronRight, "打开备份与恢复") })
    }
}

@Composable
private fun SettingsInformationCard(onAbout: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column {
            ListItem(
                headlineContent = { Text("离线与隐私") },
                supportingContent = {
                    Text("所有便签仅保存在本机，不使用网络或云同步。")
                },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "离线与隐私"
                    )
                }
            )
            ListItem(
                headlineContent = { Text("关于") },
                supportingContent = { Text("版本 ${BuildConfig.VERSION_NAME}") },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "关于随手记"
                    )
                },
                trailingContent = {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "打开关于"
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onAbout)
            )
        }
    }
}
