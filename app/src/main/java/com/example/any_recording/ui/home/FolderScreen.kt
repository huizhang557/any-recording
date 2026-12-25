package com.example.any_recording.ui.home

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.Folder
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderScreen(
    folders: List<Folder>,
    onAdd: (String, String?) -> Unit,
    onSaveFolder: (Folder, String, Boolean, String?) -> Unit,
    onDelete: (Folder) -> Unit,
    onMove: (Folder, Int) -> Unit,
    onBack: () -> Unit
) {
    var editingFolder by remember { mutableStateOf<Folder?>(null) }
    var deletingFolder by remember { mutableStateOf<Folder?>(null) }
    var folderName by remember { mutableStateOf("") }
    val displayFolders = remember { mutableStateListOf<Folder>() }
    val listState = rememberLazyListState()
    var draggingFolderId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableStateOf(0f) }

    LaunchedEffect(folders) {
        if (draggingFolderId == null) {
            displayFolders.clear()
            displayFolders.addAll(folders)
        }
    }

    fun beginAddingFolder() {
        folderName = ""
        editingFolder = Folder(name = "")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("文件夹") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = ::beginAddingFolder) { Icon(Icons.Default.Add, "添加文件夹") }
        }
    ) { paddingValues ->
        if (folders.isEmpty()) {
            EmptyFolderState(
                modifier = Modifier.fillMaxSize().padding(paddingValues).padding(horizontal = 16.dp),
                onAdd = ::beginAddingFolder
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(paddingValues).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(displayFolders, key = { _, folder -> folder.id }) { index, folder ->
                    FolderListCard(
                        folder = folder,
                        dragging = draggingFolderId == folder.id,
                        dragOffsetY = if (draggingFolderId == folder.id) dragOffsetY else 0f,
                        onDragStart = { draggingFolderId = folder.id; dragOffsetY = 0f },
                        onDrag = { delta ->
                            dragOffsetY += delta
                            val draggedInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == folder.id } ?: return@FolderListCard
                            val targetY = draggedInfo.offset + draggedInfo.size / 2 + dragOffsetY
                            val target = listState.layoutInfo.visibleItemsInfo
                                .minByOrNull { abs(it.offset + it.size / 2 - targetY) }?.index ?: index
                            val targetFolderIndex = target - listState.layoutInfo.visibleItemsInfo.firstOrNull()?.index.orZero()
                            if (targetFolderIndex in displayFolders.indices && targetFolderIndex != index) {
                                val moved = displayFolders.removeAt(index)
                                displayFolders.add(targetFolderIndex, moved)
                            }
                        },
                        onDragEnd = {
                            val finalIndex = displayFolders.indexOfFirst { it.id == folder.id }
                            val originalIndex = folders.indexOfFirst { it.id == folder.id }
                            if (finalIndex >= 0 && finalIndex != originalIndex) onMove(folder, finalIndex)
                            draggingFolderId = null
                            dragOffsetY = 0f
                        },
                        onRename = { folderName = folder.name; editingFolder = folder },
                        onDelete = { deletingFolder = folder }
                    )
                }
            }
        }
    }

    editingFolder?.let { folder ->
        FolderNameDialog(
            folder = folder,
            name = folderName,
            onNameChange = { folderName = it },
            onDismiss = { editingFolder = null },
            onSave = { name, passwordChange ->
                if (folder.id == 0L) {
                    onAdd(name, passwordChange.password)
                } else {
                    val locked = passwordChange != PasswordChange.Remove &&
                        (folder.locked || passwordChange is PasswordChange.Set)
                    val password = when (passwordChange) {
                        is PasswordChange.Set -> passwordChange.value
                        PasswordChange.Remove, PasswordChange.Unchanged -> null
                    }
                    onSaveFolder(folder, name, locked, password)
                }
                editingFolder = null
            }
        )
    }

    deletingFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { deletingFolder = null },
            title = { Text("删除文件夹？") },
            text = { Text("关联便签将移至未分类，便签不会被删除。") },
            confirmButton = { TextButton(onClick = { onDelete(folder); deletingFolder = null }) { Text("删除") } },
            dismissButton = { TextButton(onClick = { deletingFolder = null }) { Text("取消") } }
        )
    }
}

private fun Int?.orZero() = this ?: 0

@Composable
private fun FolderListCard(
    folder: Folder,
    dragging: Boolean,
    dragOffsetY: Float,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().graphicsLayer {
            translationY = dragOffsetY
            shadowElevation = if (dragging) 8.dp.toPx() else 0f
        },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        ListItem(
            headlineContent = { Text(folder.name) },
            supportingContent = if (folder.locked) ({ Text("已启用访问锁") }) else null,
            leadingContent = { Icon(Icons.Default.Folder, "文件夹：${folder.name}", tint = MaterialTheme.colorScheme.primary) },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (folder.locked) Icon(Icons.Default.Lock, "访问锁已启用")
                    IconButton(onClick = onRename) { Icon(Icons.Default.Edit, "编辑${folder.name}") }
                    IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "删除${folder.name}") }
                    Icon(
                        Icons.Default.DragHandle,
                        contentDescription = "拖动排序${folder.name}",
                        modifier = Modifier.pointerInput(folder.id) {
                            detectDragGestures(
                                onDragStart = { onDragStart() },
                                onDragEnd = onDragEnd,
                                onDragCancel = onDragEnd,
                                onDrag = { change, amount -> change.consume(); onDrag(amount.y) }
                            )
                        }
                    )
                }
            }
        )
    }
}

@Composable
private fun EmptyFolderState(modifier: Modifier, onAdd: () -> Unit) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.CreateNewFolder, "暂无文件夹", tint = MaterialTheme.colorScheme.primary)
            Text("还没有文件夹", style = MaterialTheme.typography.titleMedium)
            Text("新建文件夹，让便签更有条理。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalIconButton(onClick = onAdd) { Icon(Icons.Default.Add, "添加文件夹") }
        }
    }
}

private sealed interface PasswordChange {
    data object Unchanged : PasswordChange
    data class Set(val value: String) : PasswordChange
    data object Remove : PasswordChange
    val password: String?
        get() = when (this) {
            Unchanged, Remove -> null
            is Set -> value
        }
}

@Composable
private fun FolderNameDialog(
    folder: Folder,
    name: String,
    onNameChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, PasswordChange) -> Unit
) {
    var lockEnabled by remember(folder.id) { mutableStateOf(folder.locked) }
    var password by remember(folder.id) { mutableStateOf("") }
    var confirmation by remember(folder.id) { mutableStateOf("") }
    val passwordValid = !lockEnabled || (folder.locked && password.isBlank()) ||
        (password.length >= 4 && password == confirmation)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (folder.id == 0L) "新建文件夹" else "编辑文件夹") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, onNameChange, Modifier.fillMaxWidth(), label = { Text("文件夹名称") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(lockEnabled, { lockEnabled = it })
                    Text("访问锁")
                }
                Text("访问锁仅限制界面访问，数据库内容仍为明文，未加密。", style = MaterialTheme.typography.bodySmall)
                if (lockEnabled) {
                    OutlinedTextField(
                        password,
                        { password = it },
                        Modifier.fillMaxWidth(),
                        label = { Text(if (folder.locked) "新密码（留空保留原密码）" else "访问锁密码") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    if (password.isNotBlank() || !folder.locked) {
                        OutlinedTextField(
                            confirmation,
                            { confirmation = it },
                            Modifier.fillMaxWidth(),
                            label = { Text("确认密码") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            isError = password.isNotBlank() && password != confirmation
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val change = when {
                        !lockEnabled && folder.locked -> PasswordChange.Remove
                        lockEnabled && password.isNotBlank() -> PasswordChange.Set(password)
                        else -> PasswordChange.Unchanged
                    }
                    onSave(name, change)
                },
                enabled = name.isNotBlank() && passwordValid
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
