package com.example.any_recording.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onFolders: () -> Unit,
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
            SettingsSectionTitle("应用信息")
            SettingsInformationCard()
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
private fun SettingsInformationCard() {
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
                headlineContent = { Text("版本") },
                supportingContent = { Text("1.0.0") },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "版本信息"
                    )
                }
            )
        }
    }
}
