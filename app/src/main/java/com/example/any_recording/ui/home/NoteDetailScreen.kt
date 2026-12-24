package com.example.any_recording.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordField
import com.example.any_recording.ui.theme.recordBackgroundColor
import java.text.DateFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteDetailScreen(
    record: Record,
    fields: List<RecordField>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val visibleFields = remember { mutableStateMapOf<Long, Boolean>() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("便签详情") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "编辑便签"
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "删除便签"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NoteContentCard(record = record)
            NoteMetadataCard(record = record)
            if (fields.isNotEmpty()) {
                CustomFieldsCard(
                    fields = fields,
                    visibleFields = visibleFields
                )
            }
        }
    }
}

@Composable
private fun NoteContentCard(record: Record) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = recordBackgroundColor(record.backgroundColorId)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = record.title.ifBlank { "无标题便签" },
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "更新于 ${DateFormat.getDateTimeInstance().format(record.updatedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (record.note.isNotBlank()) {
                HorizontalDivider()
                Text(
                    text = record.note,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

@Composable
private fun NoteMetadataCard(record: Record) {
    if (record.imageUri == null && record.dueAt == null) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column {
            record.imageUri?.let { imageUri ->
                ListItem(
                    headlineContent = { Text("已附加图片") },
                    supportingContent = {
                        Text(
                            text = imageUri.take(72),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = "图片附件"
                        )
                    }
                )
            }
            record.dueAt?.let { dueAt ->
                ListItem(
                    headlineContent = { Text("到期时间") },
                    supportingContent = {
                        Text(DateFormat.getDateTimeInstance().format(dueAt))
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = "到期时间"
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun CustomFieldsCard(
    fields: List<RecordField>,
    visibleFields: MutableMap<Long, Boolean>
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("自定义字段", style = MaterialTheme.typography.titleMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column {
                fields.forEachIndexed { index, field ->
                    if (index > 0) {
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp))
                    }
                    val isVisible = visibleFields[field.id] == true
                    ListItem(
                        headlineContent = { Text(field.fieldKey) },
                        supportingContent = {
                            Text(
                                if (field.sensitive && !isVisible) "••••••" else field.fieldValue
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "字段：${field.fieldKey}"
                            )
                        },
                        trailingContent = if (field.sensitive) {
                            {
                                IconButton(
                                    onClick = {
                                        visibleFields[field.id] = !isVisible
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isVisible) {
                                            Icons.Default.VisibilityOff
                                        } else {
                                            Icons.Default.Visibility
                                        },
                                        contentDescription = if (isVisible) {
                                            "隐藏${field.fieldKey}"
                                        } else {
                                            "显示${field.fieldKey}"
                                        }
                                    )
                                }
                            }
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }
}
