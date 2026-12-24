package com.example.any_recording.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.Record
import com.example.any_recording.ui.home.formatRecordDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen(
    records: List<Record>,
    onToggle: (Record) -> Unit,
    onDetail: (Record) -> Unit,
    isRecordAccessible: (Record) -> Boolean = { true },
    onUnlockRequest: (Record) -> Unit = {},
    onNavigateToNotes: () -> Unit,
    onNavigateToFavorites: () -> Unit,
    browserEnabled: Boolean,
    onNavigateToBrowser: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("待办") }) },
        bottomBar = {
            AppNavigationBar(
                selected = AppSection.Todo,
                onNotes = onNavigateToNotes,
                onFavorites = onNavigateToFavorites,
                onTodo = {},
                browserEnabled = browserEnabled,
                onBrowser = onNavigateToBrowser,
                onSettings = onNavigateToSettings
            )
        }
    ) { paddingValues ->
        if (records.isEmpty()) {
            EmptyTodoState(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(records, key = { record -> record.id }) { record ->
                    TodoCard(
                        record = record,
                        accessible = isRecordAccessible(record),
                        onToggle = { onToggle(record) },
                        onClick = { if (isRecordAccessible(record)) onDetail(record) else onUnlockRequest(record) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TodoCard(record: Record, accessible: Boolean, onToggle: () -> Unit, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (accessible) {
                Checkbox(
                    checked = record.todoCompleted,
                    onCheckedChange = { onToggle() }
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = record.title.ifBlank { "无标题待办" },
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (record.todoCompleted) TextDecoration.LineThrough else TextDecoration.None
                    )
                    if (record.note.isNotBlank()) Text(text = record.note, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    record.dueAt?.let { dueAt -> Text(text = "到期：${formatRecordDate(dueAt)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Icon(Icons.Default.ChevronRight, "查看待办详情", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Icon(Icons.Default.Lock, "待办已锁定", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("已锁定", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun EmptyTodoState(modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "没有待办事项",
                tint = MaterialTheme.colorScheme.primary
            )
            Text("没有待办事项", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "将便签标记为待办后，会显示在这里。",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
