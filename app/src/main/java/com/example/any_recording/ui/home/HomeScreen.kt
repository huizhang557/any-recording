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
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import com.example.any_recording.ui.theme.recordBackgroundColor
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
    onNavigateToNotes: () -> Unit,
    onNavigateToFavorites: () -> Unit,
    onNavigateToTodo: () -> Unit,
    onNavigateToSettings: () -> Unit,
    isFavoritesScreen: Boolean = false
) {
    var searchVisible by remember(isFavoritesScreen) { mutableStateOf(filter.query.isNotBlank()) }
    val title = if (isFavoritesScreen) "收藏" else "便签"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onFolders) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "打开文件夹管理"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { searchVisible = !searchVisible }) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = if (searchVisible) "关闭便签搜索" else "搜索便签"
                        )
                    }
                }
            )
        },
        bottomBar = {
            AppNavigationBar(
                selected = if (isFavoritesScreen) AppSection.Favorites else AppSection.Notes,
                onNotes = onNavigateToNotes,
                onFavorites = onNavigateToFavorites,
                onTodo = onNavigateToTodo,
                onSettings = onNavigateToSettings
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "新建便签"
                )
            }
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
                    onValueChange = { query -> onFilterChange(filter.copy(query = query)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("搜索便签") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "搜索关键词")
                    },
                    singleLine = true
                )
            }

            FolderFilterRow(folders = folders, filter = filter, onFilterChange = onFilterChange)

            if (records.isEmpty()) {
                EmptyNotesState(
                    modifier = Modifier.weight(1f),
                    onAdd = onAdd,
                    isFavoritesScreen = isFavoritesScreen
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(records, key = { record -> record.id }) { record ->
                        RecordCard(
                            record = record,
                            folderName = folders.firstOrNull { it.id == record.folderId }?.name,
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
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        InputChip(
            selected = filter.folderId == null && !filter.uncategorizedOnly,
            onClick = { onFilterChange(filter.copy(folderId = null, uncategorizedOnly = false)) },
            label = { Text("全部") }
        )
        InputChip(
            selected = filter.uncategorizedOnly,
            onClick = { onFilterChange(filter.copy(folderId = null, uncategorizedOnly = true)) },
            label = { Text("未分类") }
        )
        folders.forEach { folder ->
            InputChip(
                selected = filter.folderId == folder.id,
                onClick = { onFilterChange(filter.copy(folderId = folder.id, uncategorizedOnly = false)) },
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
        colors = CardDefaults.cardColors(containerColor = recordBackgroundColor(record.backgroundColorId))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(record.title.ifBlank { "无标题便签" }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (record.note.isNotBlank()) {
                        Text(record.note, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (record.favorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (record.favorite) "取消收藏此便签" else "收藏此便签",
                        tint = if (record.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(Icons.Default.ChevronRight, contentDescription = "查看便签详情", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (folderName != null) {
                Text(
                    text = folderName,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("创建 ${DateFormat.getDateInstance().format(record.createdAt)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("更新 ${DateFormat.getDateInstance().format(record.updatedAt)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EmptyNotesState(modifier: Modifier = Modifier, onAdd: () -> Unit, isFavoritesScreen: Boolean) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalIconButton(onClick = onAdd) {
                Icon(Icons.AutoMirrored.Filled.Notes, contentDescription = "新建第一条便签")
            }
            Text(if (isFavoritesScreen) "还没有收藏便签" else "还没有便签", style = MaterialTheme.typography.titleMedium)
            Text(
                if (isFavoritesScreen) "点击便签上的星标即可收藏。" else "点击右下角新建按钮，记录重要信息。",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

enum class AppSection { Notes, Favorites, Todo, Settings }

@Composable
fun AppNavigationBar(
    selected: AppSection,
    onNotes: () -> Unit,
    onFavorites: () -> Unit,
    onTodo: () -> Unit,
    onSettings: () -> Unit
) {
    NavigationBar {
        NavigationBarItem(selected == AppSection.Notes, onNotes, { Icon(Icons.AutoMirrored.Filled.Note, "便签") }, label = { Text("便签") })
        NavigationBarItem(selected == AppSection.Favorites, onFavorites, { Icon(Icons.Default.Star, "收藏") }, label = { Text("收藏") })
        NavigationBarItem(selected == AppSection.Todo, onTodo, { Icon(Icons.Default.Today, "待办") }, label = { Text("待办") })
        NavigationBarItem(selected == AppSection.Settings, onSettings, { Icon(Icons.Default.Settings, "设置") }, label = { Text("设置") })
    }
}
