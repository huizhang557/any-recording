package com.example.any_recording.ui.home

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.consumePositionChange
import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material.icons.filled.Timer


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
import com.example.any_recording.ui.common.AppCompactIconButton
import com.example.any_recording.ui.common.AppIconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

import com.example.any_recording.data.Folder
import com.example.any_recording.data.FolderSwipeDirection
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordFilter
import com.example.any_recording.data.RecordSort
import com.example.any_recording.data.ReminderDueStatus
import com.example.any_recording.data.reminderDueStatus
import com.example.any_recording.ui.theme.recordBackgroundColor
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    records: List<Record>, folders: List<Folder>, filter: RecordFilter,
    recordImages: Map<Long, List<String>> = emptyMap(),
    onFilterChange: (RecordFilter) -> Unit, onAdd: () -> Unit, onFolders: () -> Unit,
    onDetail: (Record) -> Unit, onToggleFavorite: (Record) -> Unit,
    onTogglePinned: (Record) -> Unit = {},
    isRecordAccessible: (Record) -> Boolean = { true }, onUnlockRequest: (Record) -> Unit = {},
    isRecordLockUnlocked: (Record) -> Boolean = { true },
    onFolderUnlockRequest: (Folder) -> Unit = {},
    onNavigateToNotes: () -> Unit, onNavigateToFavorites: () -> Unit,
    onNavigateToTodo: () -> Unit, onNavigateToBilling: () -> Unit,
    onNavigateToSettings: () -> Unit = {}, onImport: () -> Unit = {}, onScan: () -> Unit = {},
    browserEnabled: Boolean = false, onNavigateToBrowser: () -> Unit = {},
    gridMode: Boolean = false, onGridModeChange: (Boolean) -> Unit = {},
    onBatchDelete: (List<Record>) -> Unit = {},
    isFavoritesScreen: Boolean = false,
    favoriteBackgroundColor: String? = null,
    pinnedBackgroundColor: String? = null,
    regularBackgroundColor: String? = null,
    folderSwipeDirection: FolderSwipeDirection = FolderSwipeDirection.LEFT_TO_NEXT
) {
    var searchVisible by remember(isFavoritesScreen) { mutableStateOf(filter.query.isNotBlank()) }
    var menuExpanded by remember { mutableStateOf(false) }
    var importSheetVisible by remember { mutableStateOf(false) }
    var sortExpanded by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<Long>() }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            nowMillis = System.currentTimeMillis()
        }
    }
    val title = if (isFavoritesScreen) "收藏" else "便签"

    if (confirmBatchDelete) AlertDialog(
        onDismissRequest = { confirmBatchDelete = false },
        title = { Text("删除所选便签？") }, text = { Text("将删除 ${selected.size} 条便签，且无法恢复。") },
        confirmButton = { androidx.compose.material3.TextButton(onClick = {
            onBatchDelete(records.filter { it.id in selected }); selected.clear(); selectionMode = false; confirmBatchDelete = false
        }) { Text("删除") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmBatchDelete = false }) { Text("取消") } }
    )

    if (importSheetVisible) ModalBottomSheet(onDismissRequest = { importSheetVisible = false }) {
        Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("便签导入", style = MaterialTheme.typography.titleLarge)
            DropdownMenuItem(text = { Column { Text("二维码导入"); Text("扫描随手记二维码并预览确认", style = MaterialTheme.typography.bodySmall) } }, leadingIcon = { Icon(Icons.Default.QrCodeScanner, "二维码导入") }, onClick = { importSheetVisible = false; onScan() })
            DropdownMenuItem(text = { Column { Text("Markdown ZIP 导入"); Text("选择单条便签 ZIP，校验后预览确认", style = MaterialTheme.typography.bodySmall) } }, leadingIcon = { Icon(Icons.Default.FileUpload, "Markdown ZIP 导入") }, onClick = { importSheetVisible = false; onImport() })
            Spacer(Modifier.height(8.dp))
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text(if (selectionMode) "已选 ${selected.size} 项" else title) },
            navigationIcon = {
                Box {
                    AppIconButton(onClick = { menuExpanded = true }) { Icon(Icons.Default.Menu, "打开菜单") }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        DropdownMenuItem(text = { Text("批量删除") }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = { menuExpanded = false; selectionMode = true; selected.clear() })
                        DropdownMenuItem(text = { Text("排序方式") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, null) }, onClick = { menuExpanded = false; sortExpanded = true })
                        DropdownMenuItem(text = { Text("便签导入") }, leadingIcon = { Icon(Icons.Default.FileUpload, null) }, onClick = { menuExpanded = false; importSheetVisible = true })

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
                    AppIconButton(onClick = {
                        selected.clear()
                        selected.addAll(records.filter(isRecordAccessible).map { it.id })
                    }) { Icon(Icons.Default.Check, "全选") }
                    AppIconButton(onClick = { confirmBatchDelete = true }, enabled = selected.isNotEmpty()) { Icon(Icons.Default.Delete, "删除所选便签") }
                    AppIconButton(onClick = { selectionMode = false; selected.clear() }) {
                        Icon(Icons.Default.Close, "取消批量删除")
                    }
                } else {
                    AppIconButton(onClick = { onGridModeChange(!gridMode) }) { Icon(if (gridMode) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView, if (gridMode) "切换为列表" else "切换为网格") }
                    AppIconButton(onClick = { searchVisible = !searchVisible }) { Icon(Icons.Default.Search, if (searchVisible) "关闭便签搜索" else "搜索便签") }
                }
            })
    }, bottomBar = {
        AppNavigationBar(
            selected = if (isFavoritesScreen) AppSection.Favorites else AppSection.Notes,
            onNotes = onNavigateToNotes,
            onFavorites = onNavigateToFavorites,
            onTodo = onNavigateToTodo,
            onBilling = onNavigateToBilling,
            browserEnabled = browserEnabled,
            onBrowser = onNavigateToBrowser
        )
    }, floatingActionButton = { FloatingActionButton(onClick = onAdd) { Icon(Icons.Default.Add, "新建便签") } }) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (searchVisible) OutlinedTextField(
                filter.query,
                { onFilterChange(filter.copy(query = it)) },
                Modifier.fillMaxWidth(),
                label = { Text("搜索便签") },
                singleLine = true,
                trailingIcon = if (filter.query.isNotEmpty()) ({ AppIconButton(onClick = { onFilterChange(filter.copy(query = "")) }) { Icon(Icons.Default.Close, "清除搜索内容") } }) else null
            )
            FolderFilterRow(folders, filter, onFilterChange, onFolderUnlockRequest)
            val changeFolderBySwipe: (Int) -> Unit = { delta ->
                val entries = folderFilterEntries(folders)
                val next = nextFolderFilterIndex(
                    folderFilterIndex(filter, folders),
                    folderNavigationDelta(delta, folderSwipeDirection),
                    entries.size
                )
                when (next) {
                    0 -> onFilterChange(filter.copy(folderId = null, uncategorizedOnly = false))
                    1 -> onFilterChange(filter.copy(folderId = null, uncategorizedOnly = true))
                    else -> folders.getOrNull(next - 2)?.let { folder ->
                        if (folder.locked) onFolderUnlockRequest(folder)
                        else onFilterChange(filter.copy(folderId = folder.id, uncategorizedOnly = false))
                    }
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .folderSwipeGesture(changeFolderBySwipe)
            ) {
                if (records.isEmpty()) EmptyNotesState(Modifier.fillMaxSize(), onAdd, isFavoritesScreen)
                else if (gridMode) LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    verticalItemSpacing = 8.dp,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(records, key = { it.id }) { record ->
                        RecordCard(record, folders.firstOrNull { it.id == record.folderId }?.name, recordImages[record.id].orEmpty(), true, selectionMode, record.id in selected, isRecordAccessible(record), record.locked && !isRecordLockUnlocked(record), nowMillis, pinnedBackgroundColor.takeIf { record.pinned } ?: favoriteBackgroundColor.takeIf { record.favorite } ?: regularBackgroundColor ?: record.backgroundColorId, { if (isRecordAccessible(record)) onDetail(record) else onUnlockRequest(record) }, { onToggleFavorite(record) }, { onTogglePinned(record) }, { toggleSelection(selected, record.id) })
                    }
                } else LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(records, key = { it.id }) { record ->
                        RecordCard(record, folders.firstOrNull { it.id == record.folderId }?.name, recordImages[record.id].orEmpty(), false, selectionMode, record.id in selected, isRecordAccessible(record), record.locked && !isRecordLockUnlocked(record), nowMillis, pinnedBackgroundColor.takeIf { record.pinned } ?: favoriteBackgroundColor.takeIf { record.favorite } ?: regularBackgroundColor ?: record.backgroundColorId, { if (isRecordAccessible(record)) onDetail(record) else onUnlockRequest(record) }, { onToggleFavorite(record) }, { onTogglePinned(record) }, { toggleSelection(selected, record.id) })
                    }
                }
            }
        }
    }
}

private fun toggleSelection(selected: MutableList<Long>, id: Long) { if (id in selected) selected.remove(id) else selected.add(id) }

@Composable
private fun FolderFilterRow(folders: List<Folder>, filter: RecordFilter, onFilterChange: (RecordFilter) -> Unit, onFolderUnlockRequest: (Folder) -> Unit) {
    val listState = rememberLazyListState()
    val selectedIndex = folderFilterIndex(filter, folders)
    LaunchedEffect(selectedIndex, folders.size) {
        if (listState.layoutInfo.totalItemsCount > 0) {
            val target = selectedIndex.coerceAtMost(listState.layoutInfo.totalItemsCount - 1)
            listState.animateScrollToItem(target, scrollOffset = -80)
        }
    }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            InputChip(filter.folderId == null && !filter.uncategorizedOnly, { onFilterChange(filter.copy(folderId = null, uncategorizedOnly = false)) }, label = { Text("全部") })
        }
        item {
            InputChip(filter.uncategorizedOnly, { onFilterChange(filter.copy(folderId = null, uncategorizedOnly = true)) }, label = { Text("未分类") })
        }
        items(folders, key = { it.id }) { folder ->
            InputChip(
                filter.folderId == folder.id,
                { if (folder.locked) onFolderUnlockRequest(folder) else onFilterChange(filter.copy(folderId = folder.id, uncategorizedOnly = false)) },
                label = { Text(folder.name) },
                leadingIcon = if (folder.locked) ({ Icon(Icons.Default.Lock, "访问锁") }) else null,
            )
        }
    }
}

private fun Modifier.folderSwipeGesture(onFolderDelta: (Int) -> Unit): Modifier = pointerInput(onFolderDelta) {
    awaitPointerEventScope {
        while (true) {
            val down = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull() ?: break
            if (!down.pressed) continue
            var totalX = 0f
            var totalY = 0f
            var horizontalLocked = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull() ?: break
                val deltaX = change.position.x - change.previousPosition.x
                val deltaY = change.position.y - change.previousPosition.y
                totalX += deltaX
                totalY += deltaY

                if (!horizontalLocked &&
                    kotlin.math.abs(totalX) >= 64f &&
                    kotlin.math.abs(totalX) > kotlin.math.abs(totalY)
                ) {
                    horizontalLocked = true
                }
                if (horizontalLocked && change.pressed) {
                    change.consumePositionChange()
                }
                if (!change.pressed) break
            }
            folderSwipeDelta(totalX, totalY)?.let(onFolderDelta)
        }
    }
}


@Composable
private fun RecordCard(record: Record, folderName: String?, imageUris: List<String>, grid: Boolean, selectionMode: Boolean, selected: Boolean, accessible: Boolean, showRecordLockIcon: Boolean, nowMillis: Long, cardBackgroundColor: String, onClick: () -> Unit, onToggleFavorite: () -> Unit, onTogglePinned: () -> Unit, onSelect: () -> Unit) {
    var imageIndex by remember(record.id, imageUris) { mutableStateOf(0) }
    val dueStatus = reminderDueStatus(record, nowMillis)
    val safeImageIndex = imageIndex.coerceIn(0, (imageUris.size - 1).coerceAtLeast(0))
    Card(
        onClick = when { selectionMode && accessible -> onSelect; selectionMode -> ({ }); else -> onClick },
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = recordBackgroundColor(cardBackgroundColor),
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Box(Modifier.fillMaxWidth()) {
        if (accessible && grid) {
            Box(Modifier.fillMaxWidth()) {
                if (imageUris.isNotEmpty()) {
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val cardHeight = maxWidth / 0.82f
                        Column(Modifier.fillMaxWidth().height(cardHeight)) {
                            Box(Modifier.fillMaxWidth().height(cardHeight * (2f / 3f)).padding(horizontal = 2.dp, vertical = 4.dp)) {
                                SafeImagePreview(imageUris[safeImageIndex], Modifier.fillMaxSize(), expandable = !selectionMode)
                                if (imageUris.size > 1 && !selectionMode) {
                                    AppCompactIconButton(
                                        onClick = { imageIndex = if (safeImageIndex == 0) imageUris.lastIndex else safeImageIndex - 1 },
                                        modifier = Modifier.align(Alignment.CenterStart),
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "上一张图片", Modifier.size(20.dp))
                                    }
                                    AppCompactIconButton(
                                        onClick = { imageIndex = if (safeImageIndex == imageUris.lastIndex) 0 else safeImageIndex + 1 },
                                        modifier = Modifier.align(Alignment.CenterEnd),
                                        contentDescription = "下一张图片",
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowForward, "下一张图片", Modifier.size(20.dp))
                                    }
                                    Text(
                                        "${safeImageIndex + 1} / ${imageUris.size}",
                                        Modifier.align(Alignment.BottomEnd).padding(4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            RecordTextContent(
                                record,
                                folderName,
                                showRecordLockIcon,
                                grid,
                                nowMillis = nowMillis,
                                imageCard = true,
                                modifier = Modifier.fillMaxWidth().height(cardHeight / 3f).padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        RecordTextContent(
                            record,
                            folderName,
                            showRecordLockIcon,
                            grid,
                            nowMillis = nowMillis,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                if (!selectionMode) {
                    dueStatus?.let { ReminderStatusIcon(it, Modifier.align(Alignment.TopEnd).padding(8.dp)) }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectionMode && !grid) Checkbox(selected, { onSelect() }, enabled = accessible)
                if (accessible) {
                    RecordTextContent(record, folderName = null, showRecordLockIcon = showRecordLockIcon, grid = false, nowMillis = nowMillis, modifier = Modifier.weight(1f))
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
                        modifier = Modifier.padding(start = 4.dp), vertical = true,
                        onTogglePinned = onTogglePinned, onToggleFavorite = onToggleFavorite, record = record
                    )
                }
                if (!grid && !selectionMode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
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
        if (selectionMode && grid && accessible) {
            Box(
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 1.dp, end = 1.dp).size(48.dp),
                contentAlignment = Alignment.TopEnd,
            ) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onSelect() },
                    modifier = Modifier.size(24.dp),
                )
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
    val rowModifier = modifier
    if (vertical) {
        Column(modifier = rowModifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy((-16).dp)) {
            AppIconButton(onClick = onTogglePinned) {
                Icon(Icons.Default.PushPin, if (record.pinned) "取消置顶" else "置顶便签", tint = if (record.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AppIconButton(onClick = onToggleFavorite) {
                Icon(if (record.favorite) Icons.Default.Star else Icons.Default.StarBorder, if (record.favorite) "取消收藏此便签" else "收藏此便签", tint = if (record.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else {
        Row(modifier = rowModifier, horizontalArrangement = Arrangement.spacedBy((-16).dp)) {
            AppIconButton(onClick = onTogglePinned) {
                Icon(Icons.Default.PushPin, if (record.pinned) "取消置顶" else "置顶便签", tint = if (record.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AppIconButton(onClick = onToggleFavorite) {
                Icon(if (record.favorite) Icons.Default.Star else Icons.Default.StarBorder, if (record.favorite) "取消收藏此便签" else "收藏此便签", tint = if (record.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RecordTextContent(record: Record, folderName: String?, showRecordLockIcon: Boolean, grid: Boolean, imageCard: Boolean = false, nowMillis: Long, modifier: Modifier = Modifier) {
    Column(
        modifier.clipToBounds().padding(horizontal = if (grid) 10.dp else 0.dp, vertical = if (grid) 6.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(record.title.ifBlank { "无标题便签" }, Modifier.weight(1f), style = if (grid) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium, maxLines = if (grid) 2 else 1, overflow = TextOverflow.Ellipsis)
            if (showRecordLockIcon) Icon(Icons.Default.Lock, "便签已加锁", tint = MaterialTheme.colorScheme.primary)
        }
        if (record.note.isNotBlank()) Text(record.note, maxLines = if (imageCard) 2 else if (grid) 4 else 2, overflow = TextOverflow.Ellipsis, style = if (grid) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (grid) folderName?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        Text("创建于 ${formatRecordDate(record.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!grid && reminderDueStatus(record, nowMillis) != null) {
            Text("到期时间：${formatRecordDate(record.dueAt ?: return@Column)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReminderStatusIcon(status: ReminderDueStatus, modifier: Modifier = Modifier) {
    val color = when (status) { ReminderDueStatus.RED -> Color(0xFFD32F2F); ReminderDueStatus.YELLOW -> Color(0xFFF9A825); ReminderDueStatus.GREEN -> Color(0xFF2E7D32) }
    Icon(Icons.Default.Timer, "到期倒计时：${when (status) { ReminderDueStatus.RED -> "紧急"; ReminderDueStatus.YELLOW -> "临近"; ReminderDueStatus.GREEN -> "未临近" }}", modifier = modifier.size(20.dp), tint = color)
}

@Composable
fun SafeImagePreview(
    imageUri: String,
    modifier: Modifier = Modifier,
    expandable: Boolean = true,
    contentScale: ContentScale = ContentScale.Fit,
) {
    val context = LocalContext.current
    var expanded by remember(imageUri) { mutableStateOf(false) }
    val bitmap = remember(imageUri) { decodeSampledLocalImage(context, imageUri) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "便签图片，点击放大查看",
            modifier = if (expandable) modifier.clickable { expanded = !expanded } else modifier,
            contentScale = contentScale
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

enum class AppSection { Notes, Favorites, Todo, Billing, Browser }

@Composable
fun AppNavigationBar(
    selected: AppSection,
    onNotes: () -> Unit,
    onFavorites: () -> Unit,
    onTodo: () -> Unit,
    onBilling: () -> Unit,
    browserEnabled: Boolean,
    onBrowser: () -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        NavigationBarItem(selected == AppSection.Notes, onNotes, { Icon(Icons.AutoMirrored.Filled.Note, "便签") }, label = { Text("便签") })
        NavigationBarItem(selected == AppSection.Favorites, onFavorites, { Icon(Icons.Default.Star, "收藏") }, label = { Text("收藏") })
        NavigationBarItem(selected == AppSection.Todo, onTodo, { Icon(Icons.Default.Today, "待办") }, label = { Text("待办") })
        NavigationBarItem(selected == AppSection.Billing, onBilling, { Icon(Icons.Default.ReceiptLong, "账单") }, label = { Text("账单") })
        if (browserEnabled) NavigationBarItem(selected == AppSection.Browser, onBrowser, { Icon(Icons.Default.Language, "浏览器") }, label = { Text("浏览器") })
    }
}
