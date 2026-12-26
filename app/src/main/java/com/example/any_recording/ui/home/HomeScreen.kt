package com.example.any_recording.ui.home

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width


import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Note
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin

import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

import com.example.any_recording.data.Folder
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordFilter
import com.example.any_recording.data.RecordSort
import com.example.any_recording.ui.theme.recordBackgroundColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    records: List<Record>, folders: List<Folder>, filter: RecordFilter,
    onFilterChange: (RecordFilter) -> Unit, onAdd: () -> Unit, onFolders: () -> Unit,
    onDetail: (Record) -> Unit, onToggleFavorite: (Record) -> Unit,
    onTogglePinned: (Record) -> Unit = {},
    isRecordAccessible: (Record) -> Boolean = { true }, onUnlockRequest: (Record) -> Unit = {},
    isRecordLockUnlocked: (Record) -> Boolean = { true },
    onFolderUnlockRequest: (Folder) -> Unit = {},
    onNavigateToNotes: () -> Unit, onNavigateToFavorites: () -> Unit,
    onNavigateToTodo: () -> Unit, onNavigateToSettings: () -> Unit,
    browserEnabled: Boolean = false, onNavigateToBrowser: () -> Unit = {},
    gridMode: Boolean = false, onGridModeChange: (Boolean) -> Unit = {},
    onBatchDelete: (List<Record>) -> Unit = {}, onReminderSettings: () -> Unit = {},
    isFavoritesScreen: Boolean = false,
    favoriteBackgroundColor: String? = null,
    pinnedBackgroundColor: String? = null,
    regularBackgroundColor: String? = null
) {
    var searchVisible by remember(isFavoritesScreen) { mutableStateOf(filter.query.isNotBlank()) }
    var menuExpanded by remember { mutableStateOf(false) }
    var sortExpanded by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<Long>() }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    val title = if (isFavoritesScreen) "收藏" else "便签"

    if (confirmBatchDelete) AlertDialog(
        onDismissRequest = { confirmBatchDelete = false },
        title = { Text("删除所选便签？") }, text = { Text("将删除 ${selected.size} 条便签，且无法恢复。") },
        confirmButton = { androidx.compose.material3.TextButton(onClick = {
            onBatchDelete(records.filter { it.id in selected }); selected.clear(); selectionMode = false; confirmBatchDelete = false
        }) { Text("删除") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmBatchDelete = false }) { Text("取消") } }
    )

    Scaffold(topBar = {
        TopAppBar(title = { Text(if (selectionMode) "已选 ${selected.size} 项" else title) },
            navigationIcon = {
                Box {
                    IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Default.Menu, "打开菜单") }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        DropdownMenuItem(text = { Text("批量删除") }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = { menuExpanded = false; selectionMode = true; selected.clear() })
                        DropdownMenuItem(text = { Text("排序方式") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, null) }, onClick = { menuExpanded = false; sortExpanded = true })
                        DropdownMenuItem(text = { Text("提醒设置") }, leadingIcon = { Icon(Icons.Default.Today, null) }, onClick = { menuExpanded = false; onReminderSettings() })
                        DropdownMenuItem(text = { Text("设置") }, leadingIcon = { Icon(Icons.Default.Settings, null) }, onClick = { menuExpanded = false; onNavigateToSettings() })
                    }
                    DropdownMenu(
                        expanded = sortExpanded,
                        onDismissRequest = { sortExpanded = false },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        listOf(RecordSort.UPDATED to "更新时间", RecordSort.CREATED to "创建时间", RecordSort.TITLE to "标题", RecordSort.DUE to "到期时间").forEach { (sort, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { onFilterChange(filter.copy(sort = sort)); sortExpanded = false })
                        }
                        DropdownMenuItem(text = { Text(if (filter.ascending) "切换为降序" else "切换为升序") }, onClick = { onFilterChange(filter.copy(ascending = !filter.ascending)); sortExpanded = false })
                    }
                }
            }, actions = {
                if (selectionMode) {
                    IconButton(onClick = { selected.clear(); selected.addAll(records.map { it.id }) }) { Icon(Icons.Default.Check, "全选") }
                    IconButton(onClick = { confirmBatchDelete = true }, enabled = selected.isNotEmpty()) { Icon(Icons.Default.Delete, "删除所选便签") }
                    IconButton(onClick = { selectionMode = false; selected.clear() }) { Text("取消") }
                } else {
                    IconButton(onClick = { onGridModeChange(!gridMode) }) { Icon(if (gridMode) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView, if (gridMode) "切换为列表" else "切换为网格") }
                    IconButton(onClick = { searchVisible = !searchVisible }) { Icon(Icons.Default.Search, if (searchVisible) "关闭便签搜索" else "搜索便签") }
                }
            })
    }, bottomBar = {
        AppNavigationBar(
            selected = if (isFavoritesScreen) AppSection.Favorites else AppSection.Notes,
            onNotes = onNavigateToNotes,
            onFavorites = onNavigateToFavorites,
            onTodo = onNavigateToTodo,
            browserEnabled = browserEnabled,
            onBrowser = onNavigateToBrowser,
            onSettings = onNavigateToSettings
        )
    }, floatingActionButton = { FloatingActionButton(onClick = onAdd) { Icon(Icons.Default.Add, "新建便签") } }) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (searchVisible) OutlinedTextField(filter.query, { onFilterChange(filter.copy(query = it)) }, Modifier.fillMaxWidth(), label = { Text("搜索便签") }, singleLine = true)
            FolderFilterRow(folders, filter, onFilterChange, onFolderUnlockRequest)
            if (records.isEmpty()) EmptyNotesState(Modifier.weight(1f), onAdd, isFavoritesScreen)
            else if (gridMode) LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                verticalItemSpacing = 8.dp,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(records, key = { it.id }) { record ->
                    RecordCard(record, folders.firstOrNull { it.id == record.folderId }?.name, true, selectionMode, record.id in selected, isRecordAccessible(record), record.locked && !isRecordLockUnlocked(record), pinnedBackgroundColor.takeIf { record.pinned } ?: favoriteBackgroundColor.takeIf { record.favorite } ?: regularBackgroundColor ?: record.backgroundColorId, { if (isRecordAccessible(record)) onDetail(record) else onUnlockRequest(record) }, { onToggleFavorite(record) }, { onTogglePinned(record) }, { toggleSelection(selected, record.id) })
                }
            } else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(records, key = { it.id }) { record ->
                    RecordCard(record, folders.firstOrNull { it.id == record.folderId }?.name, false, selectionMode, record.id in selected, isRecordAccessible(record), record.locked && !isRecordLockUnlocked(record), pinnedBackgroundColor.takeIf { record.pinned } ?: favoriteBackgroundColor.takeIf { record.favorite } ?: regularBackgroundColor ?: record.backgroundColorId, { if (isRecordAccessible(record)) onDetail(record) else onUnlockRequest(record) }, { onToggleFavorite(record) }, { onTogglePinned(record) }, { toggleSelection(selected, record.id) })
                }
            }
        }
    }
}

private fun toggleSelection(selected: MutableList<Long>, id: Long) { if (id in selected) selected.remove(id) else selected.add(id) }

@Composable
private fun FolderFilterRow(folders: List<Folder>, filter: RecordFilter, onFilterChange: (RecordFilter) -> Unit, onFolderUnlockRequest: (Folder) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        InputChip(filter.folderId == null && !filter.uncategorizedOnly, { onFilterChange(filter.copy(folderId = null, uncategorizedOnly = false)) }, label = { Text("全部") })
        InputChip(filter.uncategorizedOnly, { onFilterChange(filter.copy(folderId = null, uncategorizedOnly = true)) }, label = { Text("未分类") })
        folders.forEach { folder ->
            InputChip(
                filter.folderId == folder.id,
                { if (folder.locked) onFolderUnlockRequest(folder) else onFilterChange(filter.copy(folderId = folder.id, uncategorizedOnly = false)) },
                label = { Text(folder.name) },
                leadingIcon = if (folder.locked) ({ Icon(Icons.Default.Lock, "访问锁") }) else null
            )
        }
    }
}

@Composable
private fun RecordCard(record: Record, folderName: String?, grid: Boolean, selectionMode: Boolean, selected: Boolean, accessible: Boolean, showRecordLockIcon: Boolean, cardBackgroundColor: String, onClick: () -> Unit, onToggleFavorite: () -> Unit, onTogglePinned: () -> Unit, onSelect: () -> Unit) {
    Card(
        onClick = if (selectionMode && accessible) onSelect else onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = recordBackgroundColor(cardBackgroundColor),
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        if (accessible && grid) {
            Column {
                if (record.imageUri != null) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1.15f).padding(6.dp)) {
                        SafeImagePreview(record.imageUri, Modifier.fillMaxSize())
                        if (!selectionMode) {
                            RecordCardActions(
                                modifier = Modifier.align(Alignment.TopEnd),
                                vertical = true,
                                onTogglePinned = onTogglePinned,
                                onToggleFavorite = onToggleFavorite,
                                record = record
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, top = 6.dp, end = 6.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (!selectionMode) RecordCardActions(
                            modifier = Modifier,
                            vertical = false,
                            onTogglePinned = onTogglePinned,
                            onToggleFavorite = onToggleFavorite,
                            record = record
                        )
                    }
                }
                RecordTextContent(
                    record,
                    folderName,
                    showRecordLockIcon,
                    grid,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectionMode && accessible) Checkbox(selected, { onSelect() })
                if (accessible) {
                    RecordTextContent(record, folderName = null, showRecordLockIcon = showRecordLockIcon, grid = false, modifier = Modifier.weight(1f))
                } else {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(record.title.ifBlank { "无标题便签" }, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (showRecordLockIcon) Icon(Icons.Default.Lock, "便签已加锁", tint = MaterialTheme.colorScheme.primary)
                        }
                        Text("正文和图片已隐藏", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (accessible && !selectionMode) {
                    RecordCardActions(
                        modifier = Modifier.padding(start = 4.dp),
                        vertical = true,
                        onTogglePinned = onTogglePinned,
                        onToggleFavorite = onToggleFavorite,
                        record = record
                    )
                }
                if (!grid && !selectionMode) {
                    Box(
                        modifier = Modifier.width(28.dp).height(72.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Icon(Icons.Default.ChevronRight, "查看便签详情", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordCardActions(
    modifier: Modifier,
    vertical: Boolean,
    onTogglePinned: () -> Unit,
    onToggleFavorite: () -> Unit,
    record: Record
) {
    val rowModifier = modifier.padding(end = 2.dp, top = 2.dp)
    if (vertical) {
        Column(modifier = rowModifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-12).dp)) {
            IconButton(onClick = onTogglePinned) {
                Icon(Icons.Default.PushPin, if (record.pinned) "取消置顶" else "置顶便签", tint = if (record.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(if (record.favorite) Icons.Default.Star else Icons.Default.StarBorder, if (record.favorite) "取消收藏此便签" else "收藏此便签", tint = if (record.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else {
        Row(modifier = rowModifier, horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
            IconButton(onClick = onTogglePinned) {
                Icon(Icons.Default.PushPin, if (record.pinned) "取消置顶" else "置顶便签", tint = if (record.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(if (record.favorite) Icons.Default.Star else Icons.Default.StarBorder, if (record.favorite) "取消收藏此便签" else "收藏此便签", tint = if (record.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RecordTextContent(record: Record, folderName: String?, showRecordLockIcon: Boolean, grid: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = if (grid) 10.dp else 0.dp, vertical = if (grid) 6.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(record.title.ifBlank { "无标题便签" }, Modifier.weight(1f), style = if (grid) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium, maxLines = if (grid) 2 else 1, overflow = TextOverflow.Ellipsis)
            if (showRecordLockIcon) Icon(Icons.Default.Lock, "便签已加锁", tint = MaterialTheme.colorScheme.primary)
        }
        if (record.note.isNotBlank()) Text(record.note, maxLines = if (grid) 4 else 2, overflow = TextOverflow.Ellipsis, style = if (grid) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (grid) folderName?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

@Composable
fun SafeImagePreview(imageUri: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var expanded by remember(imageUri) { mutableStateOf(false) }
    val bitmap = remember(imageUri) {
        runCatching {
            val uri = Uri.parse(imageUri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            val sample = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 1600)
            val options = BitmapFactory.Options().apply { inSampleSize = sample; inJustDecodeBounds = false }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options)?.asImageBitmap() }
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "便签图片，点击放大查看",
            modifier = modifier.clickable { expanded = !expanded },
            contentScale = ContentScale.Fit
        )
        if (expanded) {
            Dialog(
                onDismissRequest = { expanded = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().clickable { expanded = false },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "便签图片，点击返回",
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }
    } else {
        Box(modifier, contentAlignment = Alignment.Center) { Text("图片暂不可用", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}


fun formatRecordDate(timestamp: Long): String = SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.ROOT).format(Date(timestamp))

@Composable
private fun EmptyNotesState(modifier: Modifier = Modifier, onAdd: () -> Unit, isFavoritesScreen: Boolean) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalIconButton(onClick = onAdd) { Icon(Icons.AutoMirrored.Filled.Notes, "新建第一条便签") }
        Text(if (isFavoritesScreen) "还没有收藏便签" else "还没有便签", style = MaterialTheme.typography.titleMedium)
        Text(if (isFavoritesScreen) "点击便签上的星标即可收藏。" else "点击右下角新建按钮，记录重要信息。", color = MaterialTheme.colorScheme.onSurfaceVariant)
    } }
}

enum class AppSection { Notes, Favorites, Todo, Browser, Settings }

@Composable
fun AppNavigationBar(
    selected: AppSection,
    onNotes: () -> Unit,
    onFavorites: () -> Unit,
    onTodo: () -> Unit,
    browserEnabled: Boolean,
    onBrowser: () -> Unit,
    onSettings: () -> Unit
) {
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
        NavigationBarItem(selected == AppSection.Notes, onNotes, { Icon(Icons.AutoMirrored.Filled.Note, "便签") }, label = { Text("便签") })
        NavigationBarItem(selected == AppSection.Favorites, onFavorites, { Icon(Icons.Default.Star, "收藏") }, label = { Text("收藏") })
        NavigationBarItem(selected == AppSection.Todo, onTodo, { Icon(Icons.Default.Today, "待办") }, label = { Text("待办") })
        if (browserEnabled) NavigationBarItem(selected == AppSection.Browser, onBrowser, { Icon(Icons.Default.Language, "浏览器") }, label = { Text("浏览器") })
        NavigationBarItem(selected == AppSection.Settings, onSettings, { Icon(Icons.Default.Settings, "设置") }, label = { Text("设置") })
    }
}
