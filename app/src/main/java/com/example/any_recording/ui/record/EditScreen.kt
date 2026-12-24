package com.example.any_recording.ui.record

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.BackgroundColorId
import com.example.any_recording.data.Folder
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordField
import com.example.any_recording.ui.theme.contrastTint
import com.example.any_recording.ui.theme.isValidCustomBackgroundColor
import com.example.any_recording.ui.theme.recordBackgroundColor
import java.text.DateFormat
import java.util.Calendar

private data class EditableField(val key: String, val value: String, val sensitive: Boolean, val id: Long = 0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(initial: Record, initialFields: List<RecordField>, folders: List<Folder>, selectedImageUri: String?, onPickImage: () -> Unit, onSave: (Record, List<RecordField>) -> Unit, onBack: () -> Unit) {
    var record by remember(initial.id) { mutableStateOf(initial) }
    var recordEdited by remember(initial.id) { mutableStateOf(false) }
    val fields = remember(initial.id) { mutableStateListOf<EditableField>() }
    var fieldsEdited by remember(initial.id) { mutableStateOf(false) }
    var foldersExpanded by remember { mutableStateOf(false) }
    var boldEnabled by remember { mutableStateOf(false) }
    var italicEnabled by remember { mutableStateOf(false) }
    var underlineEnabled by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val valid = record.title.isNotBlank() || record.note.isNotBlank()

    LaunchedEffect(selectedImageUri) { selectedImageUri?.let { record = record.copy(imageUri = it); recordEdited = true } }
    LaunchedEffect(initial) { if (!recordEdited) record = initial }
    LaunchedEffect(initialFields) {
        if (!fieldsEdited) {
            fields.clear()
            fields.addAll(initialFields.map { EditableField(it.fieldKey, it.fieldValue, it.sensitive, it.id) })
        }
    }

    fun updateRecord(updated: Record) { recordEdited = true; record = updated }
    fun saveRecord() = onSave(record, fields.mapIndexed { index, field -> RecordField(field.id, record.id, field.key, field.value, field.sensitive, index) })
    fun selectDateTime() {
        val calendar = Calendar.getInstance()
        record.dueAt?.let(calendar::setTimeInMillis)
        DatePickerDialog(context, { _, year, month, day ->
            TimePickerDialog(context, { _, hour, minute ->
                updateRecord(record.copy(dueAt = Calendar.getInstance().apply {
                    set(year, month, day, hour, minute, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis))
            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (record.id == 0L) "新建便签" else "编辑便签") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回上一页") } },
            actions = { IconButton(onClick = ::saveRecord, enabled = valid && fields.all { it.key.isNotBlank() }) { Icon(Icons.Default.Save, "保存便签") } }
        )
    }) { paddingValues ->
        Column(Modifier.padding(paddingValues).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ContentSection(record, ::updateRecord, boldEnabled, { boldEnabled = !boldEnabled }, italicEnabled, { italicEnabled = !italicEnabled }, underlineEnabled, { underlineEnabled = !underlineEnabled }, onPickImage)
            OrganizationSection(record, folders, foldersExpanded, { foldersExpanded = it }, ::updateRecord, ::selectDateTime)
            CustomFieldsSection(fields, { fieldsEdited = true; fields.add(EditableField("", "", false)) }, { index, field -> fieldsEdited = true; fields[index] = field }, { index -> fieldsEdited = true; fields.removeAt(index) })
            BackgroundColorSection(record.backgroundColorId) { updateRecord(record.copy(backgroundColorId = it)) }
        }
    }
}

@Composable
private fun ContentSection(record: Record, onRecordChange: (Record) -> Unit, boldEnabled: Boolean, onBoldToggle: () -> Unit, italicEnabled: Boolean, onItalicToggle: () -> Unit, underlineEnabled: Boolean, onUnderlineToggle: () -> Unit, onPickImage: () -> Unit) {
    EditorSectionCard(title = "内容") {
        OutlinedTextField(record.title, { onRecordChange(record.copy(title = it)) }, Modifier.fillMaxWidth(), label = { Text("标题") }, singleLine = true)
        Box(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = record.note,
                onValueChange = { onRecordChange(record.copy(note = it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("正文") },
                minLines = 6,
                supportingText = { Text("文字样式仅在本次编辑中预览，不会保存。") }
            )
            Row(
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 30.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorToolButton(Icons.Default.FormatBold, "切换粗体预览", boldEnabled, onBoldToggle)
                EditorToolButton(Icons.Default.FormatItalic, "切换斜体预览", italicEnabled, onItalicToggle)
                EditorToolButton(Icons.Default.FormatUnderlined, "切换下划线预览", underlineEnabled, onUnderlineToggle)
                EditorToolButton(Icons.Default.Image, "选择图片附件", false, onPickImage)
                if (record.imageUri != null) EditorToolButton(Icons.Default.Delete, "移除已选图片", false) { onRecordChange(record.copy(imageUri = null)) }
            }
        }
        if (record.imageUri != null) Text("已选择图片附件", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EditorToolButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, selected: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, description, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrganizationSection(record: Record, folders: List<Folder>, expanded: Boolean, onExpandedChange: (Boolean) -> Unit, onRecordChange: (Record) -> Unit, onSelectDateTime: () -> Unit) {
    EditorSectionCard(title = "整理与提醒") {
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = onExpandedChange) {
            OutlinedTextField(folders.firstOrNull { it.id == record.folderId }?.name ?: "未分类", {}, Modifier.menuAnchor().fillMaxWidth(), readOnly = true, label = { Text("文件夹") }, leadingIcon = { Icon(Icons.Default.Folder, "选择文件夹") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) })
            ExposedDropdownMenu(expanded, { onExpandedChange(false) }) {
                DropdownMenuItem({ Text("未分类") }, { onRecordChange(record.copy(folderId = null)); onExpandedChange(false) })
                folders.forEach { folder -> DropdownMenuItem({ Text(folder.name) }, { onRecordChange(record.copy(folderId = folder.id)); onExpandedChange(false) }) }
            }
        }
        CheckRow("加入待办", record.isTodo) { onRecordChange(record.copy(isTodo = it)) }
        CheckRow("保存到期提醒信息（不发送通知）", record.reminderEnabled) { onRecordChange(record.copy(reminderEnabled = it)) }
        FilledTonalButton(onClick = onSelectDateTime, enabled = record.reminderEnabled, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.CalendarToday, "选择日期和时间")
            Text(record.dueAt?.let { "到期：${DateFormat.getDateTimeInstance().format(it)}" } ?: "选择日期和时间", Modifier.padding(start = 8.dp))
        }
        if (record.reminderEnabled) ReminderOffsetChips(record.reminderOffsetDays) { onRecordChange(record.copy(reminderOffsetDays = it)) }
    }
}

@Composable
private fun ReminderOffsetChips(selectedDays: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(0, 3, 7, 30).forEach { days -> FilterChip(selectedDays == days, { onSelect(days) }, label = { Text("提前 $days 天") }) } }
}

@Composable
private fun CustomFieldsSection(fields: List<EditableField>, onAddField: () -> Unit, onUpdateField: (Int, EditableField) -> Unit, onRemoveField: (Int) -> Unit) {
    EditorSectionCard("自定义字段", titleAction = { IconButton(onClick = onAddField) { Icon(Icons.Default.Add, "添加自定义字段") } }) {
        fields.forEachIndexed { index, field ->
            if (index > 0) HorizontalDivider()
            Text("字段 ${index + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            EditableFieldEditor(field, { onUpdateField(index, it) }, { onRemoveField(index) })
        }
    }
}

@Composable
private fun EditableFieldEditor(field: EditableField, onChanged: (EditableField) -> Unit, onRemove: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(field.key, { onChanged(field.copy(key = it)) }, Modifier.fillMaxWidth(), label = { Text("字段名称") }, singleLine = true)
        OutlinedTextField(field.value, { onChanged(field.copy(value = it)) }, Modifier.fillMaxWidth(), label = { Text("字段内容") })
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChanged(field.copy(sensitive = !field.sensitive)) }) {
                Icon(if (field.sensitive) Icons.Default.VisibilityOff else Icons.Default.Visibility, if (field.sensitive) "取消敏感字段" else "设为敏感字段", tint = if (field.sensitive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(if (field.sensitive) "敏感字段：详情页默认隐藏" else "普通字段：点击眼睛设为敏感", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, "删除此字段") }
        }
    }
}

@Composable
private fun BackgroundColorSection(selectedColor: String, onColorSelected: (String) -> Unit) {
    var customColorDialogOpen by remember { mutableStateOf(false) }
    EditorSectionCard("背景色") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BackgroundColorId.presetEntries.forEach { color -> BackgroundColorOption(color, selectedColor, { onColorSelected(color) }) }
            IconButton(onClick = { customColorDialogOpen = true }) { Icon(Icons.Default.Palette, "自定义背景色", tint = MaterialTheme.colorScheme.primary) }
        }
        if (isValidCustomBackgroundColor(selectedColor)) Text("当前自定义色：$selectedColor", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (customColorDialogOpen) {
        CustomColorDialog(initialColor = selectedColor.takeIf(::isValidCustomBackgroundColor) ?: "#6750A4", onDismiss = { customColorDialogOpen = false }, onConfirm = { color -> onColorSelected(color); customColorDialogOpen = false })
    }
}

@Composable
private fun BackgroundColorOption(color: String, selectedColor: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        val background = recordBackgroundColor(color)
        Box(Modifier.size(36.dp).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
            Icon(if (selectedColor == color) Icons.Default.Check else Icons.Default.Colorize, "${backgroundColorLabel(color)}背景色", tint = background.contrastTint())
        }
    }
}

@Composable
private fun CustomColorDialog(initialColor: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var value by remember(initialColor) { mutableStateOf(initialColor) }
    val normalizedValue = value.trim().uppercase()
    val isValid = isValidCustomBackgroundColor(normalizedValue)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义背景色") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("输入 HEX 颜色，例如 #6750A4。保存后会随便签保留。")
                OutlinedTextField(value, { value = it }, Modifier.fillMaxWidth(), label = { Text("HEX 颜色") }, singleLine = true, isError = value.isNotBlank() && !isValid, supportingText = { if (value.isNotBlank() && !isValid) Text("请输入 #RRGGBB 或 #AARRGGBB") })
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(normalizedValue) }, enabled = isValid) { Text("应用") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun EditorSectionCard(title: String, titleAction: @Composable (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); titleAction?.invoke() }; content() } }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) { Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked, onCheckedChange); Text(label, Modifier.padding(start = 8.dp)) } }

private fun backgroundColorLabel(color: String): String = when (color) {
    BackgroundColorId.PURPLE -> "紫色"
    BackgroundColorId.GREEN -> "绿色"
    BackgroundColorId.YELLOW -> "黄色"
    BackgroundColorId.BLUE -> "蓝色"
    else -> "自定义"
}
