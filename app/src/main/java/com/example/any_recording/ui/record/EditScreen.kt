package com.example.any_recording.ui.record

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.BackgroundColorId
import com.example.any_recording.data.Folder
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordField
import java.text.DateFormat
import java.util.Calendar

private data class EditableField(
    val key: String,
    val value: String,
    val sensitive: Boolean,
    val id: Long = 0
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(
    initial: Record,
    initialFields: List<RecordField>,
    folders: List<Folder>,
    onPickImage: () -> Unit,
    onSave: (Record, List<RecordField>) -> Unit,
    onBack: () -> Unit
) {
    var record by remember { mutableStateOf(initial) }
    val fields = remember {
        mutableStateListOf<EditableField>().apply {
            addAll(
                initialFields.map { field ->
                    EditableField(
                        key = field.fieldKey,
                        value = field.fieldValue,
                        sensitive = field.sensitive,
                        id = field.id
                    )
                }
            )
        }
    }
    var foldersExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val valid = record.title.isNotBlank() || record.note.isNotBlank()

    fun saveRecord() {
        onSave(
            record,
            fields.mapIndexed { index, field ->
                RecordField(
                    id = field.id,
                    recordId = record.id,
                    fieldKey = field.key,
                    fieldValue = field.value,
                    sensitive = field.sensitive,
                    sortOrder = index
                )
            }
        )
    }

    fun selectDateTime() {
        val calendar = Calendar.getInstance()
        record.dueAt?.let(calendar::setTimeInMillis)
        DatePickerDialog(
            context,
            { _, year, month, day ->
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        record = record.copy(
                            dueAt = Calendar.getInstance().apply {
                                set(year, month, day, hour, minute, 0)
                                set(Calendar.MILLISECOND, 0)
                            }.timeInMillis
                        )
                    },
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                    true
                ).show()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (initial.id == 0L) "新建便签" else "编辑便签") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = ::saveRecord,
                        enabled = valid && fields.all { field -> field.key.isNotBlank() }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = "保存便签"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ContentSection(
                record = record,
                onRecordChange = { record = it }
            )
            OrganizationSection(
                record = record,
                folders = folders,
                expanded = foldersExpanded,
                onExpandedChange = { foldersExpanded = it },
                onRecordChange = { record = it },
                onSelectDateTime = ::selectDateTime
            )
            AttachmentSection(
                imageUri = record.imageUri,
                onPickImage = onPickImage,
                onRemoveImage = { record = record.copy(imageUri = null) }
            )
            CustomFieldsSection(
                fields = fields,
                onAddField = { fields.add(EditableField("", "", false)) },
                onUpdateField = { index, field -> fields[index] = field },
                onRemoveField = { index -> fields.removeAt(index) }
            )
            BackgroundColorSection(
                selectedColor = record.backgroundColorId,
                onColorSelected = { color ->
                    record = record.copy(backgroundColorId = color)
                }
            )
        }
    }
}

@Composable
private fun ContentSection(record: Record, onRecordChange: (Record) -> Unit) {
    EditorSectionCard(title = "内容") {
        OutlinedTextField(
            value = record.title,
            onValueChange = { title -> onRecordChange(record.copy(title = title)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("标题") },
            singleLine = true
        )
        OutlinedTextField(
            value = record.note,
            onValueChange = { note -> onRecordChange(record.copy(note = note)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("正文") },
            minLines = 5
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrganizationSection(
    record: Record,
    folders: List<Folder>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onRecordChange: (Record) -> Unit,
    onSelectDateTime: () -> Unit
) {
    EditorSectionCard(title = "整理与提醒") {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = onExpandedChange
        ) {
            OutlinedTextField(
                value = folders.firstOrNull { folder -> folder.id == record.folderId }?.name
                    ?: "未分类",
                onValueChange = {},
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth(),
                readOnly = true,
                label = { Text("文件夹") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = "选择文件夹"
                    )
                },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) }
            ) {
                DropdownMenuItem(
                    text = { Text("未分类") },
                    onClick = {
                        onRecordChange(record.copy(folderId = null))
                        onExpandedChange(false)
                    }
                )
                folders.forEach { folder ->
                    DropdownMenuItem(
                        text = { Text(folder.name) },
                        onClick = {
                            onRecordChange(record.copy(folderId = folder.id))
                            onExpandedChange(false)
                        }
                    )
                }
            }
        }
        CheckRow(
            label = "加入待办",
            checked = record.isTodo,
            onCheckedChange = { isTodo -> onRecordChange(record.copy(isTodo = isTodo)) }
        )
        CheckRow(
            label = "保存到期提醒信息（不发送通知）",
            checked = record.reminderEnabled,
            onCheckedChange = { enabled ->
                onRecordChange(record.copy(reminderEnabled = enabled))
            }
        )
        FilledTonalButton(
            onClick = onSelectDateTime,
            enabled = record.reminderEnabled,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.CalendarToday,
                contentDescription = "选择日期和时间"
            )
            Text(
                text = record.dueAt?.let { dueAt ->
                    "到期：${DateFormat.getDateTimeInstance().format(dueAt)}"
                } ?: "选择日期和时间",
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        if (record.reminderEnabled) {
            ReminderOffsetChips(
                selectedDays = record.reminderOffsetDays,
                onSelect = { days ->
                    onRecordChange(record.copy(reminderOffsetDays = days))
                }
            )
        }
    }
}

@Composable
private fun ReminderOffsetChips(selectedDays: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(0, 3, 7, 30).forEach { days ->
            FilterChip(
                selected = selectedDays == days,
                onClick = { onSelect(days) },
                label = { Text("提前 $days 天") }
            )
        }
    }
}

@Composable
private fun AttachmentSection(
    imageUri: String?,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit
) {
    EditorSectionCard(title = "附件") {
        FilledTonalButton(onClick = onPickImage) {
            Icon(
                imageVector = Icons.Default.Image,
                contentDescription = "选择图片"
            )
            Text("选择图片", modifier = Modifier.padding(start = 8.dp))
        }
        if (imageUri != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "已选择图片",
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(onClick = onRemoveImage) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "移除图片"
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomFieldsSection(
    fields: List<EditableField>,
    onAddField: () -> Unit,
    onUpdateField: (Int, EditableField) -> Unit,
    onRemoveField: (Int) -> Unit
) {
    EditorSectionCard(title = "自定义字段") {
        fields.forEachIndexed { index, field ->
            if (index > 0) {
                HorizontalDivider()
            }
            EditableFieldEditor(
                field = field,
                onChanged = { updatedField -> onUpdateField(index, updatedField) },
                onRemove = { onRemoveField(index) }
            )
        }
        FilledTonalButton(onClick = onAddField) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "添加自定义字段"
            )
            Text("添加字段", modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun EditableFieldEditor(
    field: EditableField,
    onChanged: (EditableField) -> Unit,
    onRemove: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = field.key,
            onValueChange = { key -> onChanged(field.copy(key = key)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("字段名称") },
            singleLine = true
        )
        OutlinedTextField(
            value = field.value,
            onValueChange = { value -> onChanged(field.copy(value = value)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("字段内容") }
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = field.sensitive,
                onCheckedChange = { sensitive ->
                    onChanged(field.copy(sensitive = sensitive))
                }
            )
            Icon(
                imageVector = Icons.Default.Visibility,
                contentDescription = "敏感字段"
            )
            Text(
                text = "敏感字段",
                modifier = Modifier
                    .padding(start = 8.dp)
                    .weight(1f)
            )
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "删除字段"
                )
            }
        }
    }
}

@Composable
private fun BackgroundColorSection(
    selectedColor: String,
    onColorSelected: (String) -> Unit
) {
    EditorSectionCard(title = "背景色") {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BackgroundColorId.entries.forEach { color ->
                FilterChip(
                    selected = selectedColor == color,
                    onClick = { onColorSelected(color) },
                    label = { Text(backgroundColorLabel(color)) }
                )
            }
        }
    }
}

@Composable
private fun EditorSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun CheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, modifier = Modifier.padding(start = 8.dp))
    }
}

private fun backgroundColorLabel(color: String): String = when (color) {
    BackgroundColorId.DEFAULT -> "默认"
    BackgroundColorId.PRIMARY -> "主色"
    BackgroundColorId.SECONDARY -> "辅助色"
    BackgroundColorId.TERTIARY -> "强调色"
    else -> color
}
