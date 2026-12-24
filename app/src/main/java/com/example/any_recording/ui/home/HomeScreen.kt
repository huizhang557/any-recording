package com.example.any_recording.ui.home

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Note
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.Folder
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordFilter
import java.text.DateFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    records: List<Record>,
    folders: List<Folder>,
    filter: RecordFilter,
    onFilterChange: (RecordFilter) -> Unit,
    onAdd: () -> Unit,
    onFolders: () -> Unit,
    onDetail: (Record) -> Unit,
    onToggleFavorite: (Record) -> Unit,
    onNavigateToTodo: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    var searchVisible by remember { mutableStateOf(filter.query.isNotBlank()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("便签") },
                navigationIcon = {
                    IconButton(onClick = onFolders) {
                        Icon(
                            imageVector = Icons.Default.CreateNewFolder,
                            contentDescription = "管理文件夹"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { searchVisible = !searchVisible }) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = if (searchVisible) "收起搜索" else "搜索便签"
                        )
                    }
                }
            )
        },
        bottomBar = {
            AppNavigationBar(
                selected = AppSection.Notes,
                onNotes = {},
                onTodo = onNavigateToTodo,
                onSettings = onNavigateToSettings
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "新建便签"
                    )
                },
                text = { Text("新建") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (searchVisible) {
                OutlinedTextField(
                    value = filter.query,
                    onValueChange = { query ->
                        onFilterChange(filter.copy(query = query))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("搜索便签") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "搜索关键词"
                        )
                    },
                    singleLine = true
                )
            }

            FolderFilterRow(
                folders = folders,
                filter = filter,
                onFilterChange = onFilterChange
            )

            if (records.isEmpty()) {
                EmptyNotesState(
                    modifier = Modifier.weight(1f),
                    onAdd = onAdd
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(records, key = { record -> record.id }) { record ->
                        RecordCard(
                            record = record,
                            folderName = folders.firstOrNull { folder ->
                                folder.id == record.folderId
                            }?.name,
                            onClick = { onDetail(record) },
                            onToggleFavorite = { onToggleFavorite(record) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderFilterRow(
    folders: List<Folder>,
    filter: RecordFilter,
    onFilterChange: (RecordFilter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        InputChip(
            selected = filter.folderId == null && !filter.uncategorizedOnly,
            onClick = {
                onFilterChange(filter.copy(folderId = null, uncategorizedOnly = false))
            },
            label = { Text("全部") }
        )
        InputChip(
            selected = filter.uncategorizedOnly,
            onClick = {
                onFilterChange(filter.copy(folderId = null, uncategorizedOnly = true))
            },
            label = { Text("未分类") }
        )
        folders.forEach { folder ->
            InputChip(
                selected = filter.folderId == folder.id,
                onClick = {
                    onFilterChange(filter.copy(folderId = folder.id, uncategorizedOnly = false))
                },
                label = { Text(folder.name) }
            )
        }
    }
}

@Composable
private fun RecordCard(
    record: Record,
    folderName: String?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalIconButton(onClick = onClick) {
                Icon(
                    imageVector = if (record.isTodo) Icons.Default.Today else Icons.AutoMirrored.Filled.Note,
                    contentDescription = if (record.isTodo) "待办便签" else "打开便签"
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = record.title.ifBlank { "无标题便签" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (record.note.isNotBlank()) {
                    Text(
                        text = record.note,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                RecordMetadata(
                    folderName = folderName,
                    updatedAt = record.updatedAt
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (record.favorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = if (record.favorite) "取消收藏" else "收藏便签",
                    tint = if (record.favorite) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "查看便签详情",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RecordMetadata(folderName: String?, updatedAt: Long) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (folderName != null) {
            Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = "所属文件夹",
                tint = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = folderName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = DateFormat.getDateInstance().format(updatedAt),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyNotesState(modifier: Modifier = Modifier, onAdd: () -> Unit) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalIconButton(onClick = onAdd) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Notes,
                    contentDescription = "新建第一条便签"
                )
            }
            Text("还没有便签", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "点击“新建”，记录重要信息。",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

enum class AppSection {
    Notes,
    Todo,
    Settings
}

@Composable
fun AppNavigationBar(
    selected: AppSection,
    onNotes: () -> Unit,
    onTodo: () -> Unit,
    onSettings: () -> Unit
) {
    NavigationBar {
        NavigationBarItem(
            selected = selected == AppSection.Notes,
            onClick = onNotes,
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Note,
                    contentDescription = "便签"
                )
            },
            label = { Text("便签") }
        )
        NavigationBarItem(
            selected = selected == AppSection.Todo,
            onClick = onTodo,
            icon = {
                Icon(
                    imageVector = Icons.Default.Today,
                    contentDescription = "待办"
                )
            },
            label = { Text("待办") }
        )
        NavigationBarItem(
            selected = selected == AppSection.Settings,
            onClick = onSettings,
            icon = {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "设置"
                )
            },
            label = { Text("设置") }
        )
    }
}
