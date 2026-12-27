package com.example.any_recording.ui.record

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.AccessLock
import com.example.any_recording.data.Folder
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordField
import com.example.any_recording.data.RichTextAlignment
import com.example.any_recording.data.RichTextBlock
import com.example.any_recording.data.RichTextBlockType
import com.example.any_recording.data.RichTextDocument
import com.example.any_recording.data.RichTextJsonCodec
import com.example.any_recording.data.RichTextSpan
import com.example.any_recording.data.RichTextValidator
import com.example.any_recording.ui.home.NewFolderDialog
import com.example.any_recording.ui.home.formatRecordDate
import com.example.any_recording.ui.home.SafeImagePreview
import java.util.Calendar

private data class EditableField(val key: String, val value: String, val sensitive: Boolean, val id: Long = 0)

private const val MAX_RECORD_IMAGES = 9

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(initial: Record, initialFields: List<RecordField>, initialImageUris: List<String>, folders: List<Folder>, selectedImageUris: List<String>, onPickImage: () -> Unit, onAddFolder: (String, String?, (Long) -> Unit) -> Unit, onSave: (Record, List<RecordField>, List<String>) -> Unit, onBack: () -> Unit) {
    var record by remember(initial.id) { mutableStateOf(initial) }
    var document by remember(initial.id) { mutableStateOf(RichTextJsonCodec.decodeOrPlainText(initial.richTextJson, initial.note)) }
    var recordEdited by remember(initial.id) { mutableStateOf(false) }
    val fields = remember(initial.id) { mutableStateListOf<EditableField>() }
    val imageUris = remember(initial.id) { mutableStateListOf<String>() }
    var imagesEdited by remember(initial.id) { mutableStateOf(false) }
    var fieldsEdited by remember(initial.id) { mutableStateOf(false) }
    var foldersExpanded by remember { mutableStateOf(false) }
    var newFolderDialog by remember { mutableStateOf(false) }
    var lockEnabled by remember(initial.id) { mutableStateOf(initial.locked) }
    var lockPassword by remember(initial.id) { mutableStateOf("") }
    var lockConfirmation by remember(initial.id) { mutableStateOf("") }
    var lockValidationError by remember(initial.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val hasNoteContent = record.title.isNotBlank() || document.plainText().isNotBlank()
    val lockPasswordValid = !lockEnabled ||
        (initial.locked && lockPassword.isBlank()) ||
        (lockPassword.length >= 4 && lockPassword == lockConfirmation)
    val lockNeedsPassword = lockEnabled && !initial.locked && lockPassword.isBlank()

    LaunchedEffect(selectedImageUris) {
        val additions = selectedImageUris.filter { it !in imageUris }.take((MAX_RECORD_IMAGES - imageUris.size).coerceAtLeast(0))
        if (additions.isNotEmpty()) {
            imageUris.addAll(additions)
            imagesEdited = true
        }
    }
    LaunchedEffect(initialImageUris) {
        if (!imagesEdited) {
            imageUris.clear()
            imageUris.addAll(initialImageUris.take(MAX_RECORD_IMAGES))
        }
    }
    LaunchedEffect(initial) { if (!recordEdited) { record = initial; document = RichTextJsonCodec.decodeOrPlainText(initial.richTextJson, initial.note) } }
    LaunchedEffect(initialFields) {
        if (!fieldsEdited) {
            fields.clear()
            fields.addAll(initialFields.map { EditableField(it.fieldKey, it.fieldValue, it.sensitive, it.id) })
        }
    }

    fun updateRecord(updated: Record) { recordEdited = true; record = updated }
    fun saveRecord() {
        if (!hasNoteContent || !lockPasswordValid || fields.any { it.key.isBlank() }) {
            lockValidationError = lockEnabled && !lockPasswordValid
            return
        }
        lockValidationError = false
        val safeDocument = document.normalized()
        val lockedRecord = when {
            !lockEnabled -> record.copy(locked = false, passwordSalt = null, passwordVerifier = null)
            lockPassword.isBlank() -> record
            else -> {
                val salt = AccessLock.salt()
                record.copy(
                    locked = true,
                    passwordSalt = salt,
                    passwordVerifier = AccessLock.verifier(lockPassword.toCharArray(), salt)
                )
            }
        }
        onSave(
            lockedRecord.copy(note = safeDocument.plainText(), richTextJson = RichTextJsonCodec.encode(safeDocument), imageUri = imageUris.firstOrNull()),
            fields.filter { it.key.isNotBlank() }.mapIndexed { index, field -> RecordField(field.id, record.id, field.key.trim(), field.value, field.sensitive, index) },
            imageUris.toList()
        )
    }
    fun selectDateTime() {
        val calendar = Calendar.getInstance(); record.dueAt?.let(calendar::setTimeInMillis)
        DatePickerDialog(context, { _, year, month, day -> TimePickerDialog(context, { _, hour, minute ->
            updateRecord(record.copy(dueAt = Calendar.getInstance().apply { set(year, month, day, hour, minute, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis))
        }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show() }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
    }

    Scaffold(topBar = { TopAppBar(title = { Text(if (record.id == 0L) "新建便签" else "编辑便签") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回上一页") } }, actions = { IconButton(onClick = ::saveRecord, enabled = hasNoteContent && fields.all { it.key.isNotBlank() }) { Icon(Icons.Default.Save, "保存便签") } }) }) { paddingValues ->
        Column(Modifier.padding(paddingValues).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EditorSectionCard("内容") {
                OutlinedTextField(record.title, { updateRecord(record.copy(title = it)) }, Modifier.fillMaxWidth(), label = { Text("标题") }, singleLine = true)
                SingleLineRichTextEditor(document, { document = it }, onPickImage, imageUris.isNotEmpty(), imageUris.size < MAX_RECORD_IMAGES, { imageUris.clear(); imagesEdited = true })
                if (imageUris.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        imageUris.forEach { imageUri ->
                            Box(Modifier.size(180.dp)) {
                                SafeImagePreview(imageUri, Modifier.fillMaxWidth().height(180.dp))
                                IconButton(
                                    onClick = { imageUris.remove(imageUri); imagesEdited = true },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) { Icon(Icons.Default.Delete, "删除这张图片") }
                            }
                        }
                    }
                }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (imageUris.size >= MAX_RECORD_IMAGES) "最多添加 $MAX_RECORD_IMAGES 张图片" else "已添加 ${imageUris.size}/$MAX_RECORD_IMAGES 张图片",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (imageUris.size >= MAX_RECORD_IMAGES) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("照片不参与数据迁移", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
            OrganizationSection(record, folders, foldersExpanded, { foldersExpanded = it }, ::updateRecord, ::selectDateTime, { newFolderDialog = true })
            AccessLockSection(
                lockEnabled = lockEnabled,
                onLockEnabledChange = { lockEnabled = it },
                password = lockPassword,
                onPasswordChange = { lockPassword = it },
                confirmation = lockConfirmation,
                onConfirmationChange = { lockConfirmation = it; lockValidationError = false },
                hasExistingLock = initial.locked,
                validationError = lockValidationError,
                lockNeedsPassword = lockNeedsPassword
            )
            CustomFieldsSection(fields, { fieldsEdited = true; fields.add(EditableField("", "", false)) }, { index, field -> fieldsEdited = true; fields[index] = field }, { index -> fieldsEdited = true; fields.removeAt(index) })
        }
    }
    if (newFolderDialog) NewFolderDialog(
        onDismiss = { newFolderDialog = false },
        onCreate = { name, password ->
            onAddFolder(name, password) { newId ->
                updateRecord(record.copy(folderId = newId))
                newFolderDialog = false
            }
        }
    )
}

@Composable
private fun RichTextDocumentEditor(document: RichTextDocument, onChange: (RichTextDocument) -> Unit, onPickImage: () -> Unit, hasImage: Boolean, onRemoveImage: () -> Unit) {
    val blocks = document.blocks
    Text("富文本正文", style = MaterialTheme.typography.labelLarge)
    Text("每个块可设置段落类型、对齐及整块文字样式；链接仅允许 http/https。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    blocks.forEachIndexed { index, block ->
        RichTextBlockEditor(index + 1, block, { changed -> onChange(document.copy(blocks = blocks.toMutableList().apply { set(index, changed) })) },
            onDelete = if (blocks.size > 1) { { onChange(document.copy(blocks = blocks.toMutableList().apply { removeAt(index) })) } } else null)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { onChange(document.copy(blocks = blocks + RichTextBlock())) }) { Icon(Icons.Default.Add, null); Text("添加段落", Modifier.padding(start = 4.dp)) }
        IconButton(onClick = onPickImage) { Icon(Icons.Default.Image, "选择图片附件") }
        if (hasImage) IconButton(onClick = onRemoveImage) { Icon(Icons.Default.Delete, "移除已选图片") }
    }
}

@Composable
private fun RichTextBlockEditor(number: Int, block: RichTextBlock, onChange: (RichTextBlock) -> Unit, onDelete: (() -> Unit)?) {
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text("正文块 $number", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge); onDelete?.let { IconButton(onClick = it) { Icon(Icons.Default.Delete, "删除正文块") } } }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RichTextBlockType.entries.forEach { type -> FilterChip(block.type == type, { onChange(block.copy(type = type)) }, label = { Text(blockTypeLabel(type)) }) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RichTextAlignment.entries.forEach { alignment -> FilterChip(block.alignment == alignment, { onChange(block.copy(alignment = alignment)) }, label = { Text(alignmentLabel(alignment)) }) }
        }
        OutlinedTextField(block.text, { onChange(block.copy(text = it)) }, Modifier.fillMaxWidth(), label = { Text("文本") }, minLines = 3)
        val span = block.spans.firstOrNull() ?: RichTextSpan(0, block.text.length)
        Text("整块样式（保存为文本 span）", style = MaterialTheme.typography.labelMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StyleChip("粗体", span.bold) { updateWholeBlockSpan(block, span.copy(bold = !span.bold), onChange) }
            StyleChip("斜体", span.italic) { updateWholeBlockSpan(block, span.copy(italic = !span.italic), onChange) }
            StyleChip("下划线", span.underline) { updateWholeBlockSpan(block, span.copy(underline = !span.underline), onChange) }
        }
        OutlinedTextField(span.color.orEmpty(), { color -> updateWholeBlockSpan(block, span.copy(color = color.ifBlank { null }), onChange) }, Modifier.fillMaxWidth(), label = { Text("文字颜色（#RRGGBB）") }, singleLine = true)
        OutlinedTextField(span.link.orEmpty(), { link -> updateWholeBlockSpan(block, span.copy(link = link.ifBlank { null }), onChange) }, Modifier.fillMaxWidth(), label = { Text("链接（http/https）") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), isError = span.link != null && !RichTextValidator.isSafeLink(span.link))
    } }
}

private fun updateWholeBlockSpan(block: RichTextBlock, span: RichTextSpan, onChange: (RichTextBlock) -> Unit) {
    val adjusted = span.copy(start = 0, end = block.text.length).normalizedFor(block.text)
    onChange(block.copy(spans = listOfNotNull(adjusted)))
}
@Composable private fun StyleChip(label: String, selected: Boolean, onClick: () -> Unit) = FilterChip(selected, onClick, label = { Text(label) })
private fun blockTypeLabel(type: RichTextBlockType): String = when (type) { RichTextBlockType.PARAGRAPH -> "正文"; RichTextBlockType.SUBHEADING -> "小标题"; RichTextBlockType.TITLE -> "标题"; RichTextBlockType.ORDERED_LIST -> "有序列表"; RichTextBlockType.UNORDERED_LIST -> "无序列表" }
private fun alignmentLabel(alignment: RichTextAlignment): String = when (alignment) { RichTextAlignment.START -> "左对齐"; RichTextAlignment.CENTER -> "居中"; RichTextAlignment.END -> "右对齐" }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrganizationSection(record: Record, folders: List<Folder>, expanded: Boolean, onExpandedChange: (Boolean) -> Unit, onRecordChange: (Record) -> Unit, onSelectDateTime: () -> Unit, onAddFolder: () -> Unit) {
    EditorSectionCard("整理与提醒") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = onExpandedChange, modifier = Modifier.weight(1f)) { OutlinedTextField(folders.firstOrNull { it.id == record.folderId }?.name ?: "未分类", {}, Modifier.menuAnchor().fillMaxWidth(), readOnly = true, label = { Text("文件夹") }, leadingIcon = { Icon(Icons.Default.Folder, "选择文件夹") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }); ExposedDropdownMenu(expanded, { onExpandedChange(false) }) { DropdownMenuItem({ Text("未分类") }, { onRecordChange(record.copy(folderId = null)); onExpandedChange(false) }); folders.forEach { folder -> DropdownMenuItem({ Text(folder.name) }, { onRecordChange(record.copy(folderId = folder.id)); onExpandedChange(false) }) } } }
            IconButton(onClick = onAddFolder) { Icon(Icons.Default.CreateNewFolder, "快速新建文件夹") }
        }
        CheckRow("加入待办", record.isTodo) { onRecordChange(record.copy(isTodo = it)) }
        CheckRow("启用本地到期通知", record.reminderEnabled) { onRecordChange(record.copy(reminderEnabled = it)) }
        FilledTonalButton(onClick = onSelectDateTime, enabled = record.reminderEnabled, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.CalendarToday, null); Text(record.dueAt?.let { "到期：${formatRecordDate(it)}" } ?: "选择日期和时间", Modifier.padding(start = 8.dp)) }
        if (record.reminderEnabled) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(0, 3, 7, 30).forEach { days -> FilterChip(record.reminderOffsetDays == days, { onRecordChange(record.copy(reminderOffsetDays = days)) }, label = { Text("提前 $days 天") }) } }
    }
}
@Composable
private fun AccessLockSection(
    lockEnabled: Boolean,
    onLockEnabledChange: (Boolean) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    confirmation: String,
    onConfirmationChange: (String) -> Unit,
    hasExistingLock: Boolean,
    validationError: Boolean,
    lockNeedsPassword: Boolean
) {
    EditorSectionCard("访问锁") {
        CheckRow("启用访问锁", lockEnabled, onLockEnabledChange)
        Text("访问锁仅限制界面访问，数据库内容仍为明文，未加密。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (lockEnabled) {
            OutlinedTextField(
                password,
                onPasswordChange,
                Modifier.fillMaxWidth(),
                label = { Text(if (hasExistingLock) "新密码（留空保留原密码）" else "访问锁密码") },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                singleLine = true,
                isError = validationError && password.length < 4,
                supportingText = {
                    if (validationError && password.length < 4) Text("访问锁密码至少需要 4 位")
                    else if (lockNeedsPassword) Text("勾选访问锁后必须设置至少 4 位密码才能保存")
                }
            )
            if (password.isNotBlank() || !hasExistingLock) {
                OutlinedTextField(
                    confirmation,
                    onConfirmationChange,
                    Modifier.fillMaxWidth(),
                    label = { Text("确认密码") },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    singleLine = true,
                    isError = validationError && password != confirmation,
                    supportingText = {
                        if (validationError && password != confirmation) Text("两次输入的密码不一致")
                        else if (lockNeedsPassword) Text("请再次输入密码进行确认")
                    }
                )
            }
        }
    }
}

@Composable private fun CustomFieldsSection(fields: List<EditableField>, onAddField: () -> Unit, onUpdateField: (Int, EditableField) -> Unit, onRemoveField: (Int) -> Unit) { EditorSectionCard("自定义字段", titleAction = { IconButton(onClick = onAddField) { Icon(Icons.Default.Add, "添加自定义字段") } }) { fields.forEachIndexed { index, field -> if (index > 0) HorizontalDivider(); OutlinedTextField(field.key, { onUpdateField(index, field.copy(key = it)) }, Modifier.fillMaxWidth(), label = { Text("字段名称") }, singleLine = true); OutlinedTextField(field.value, { onUpdateField(index, field.copy(value = it)) }, Modifier.fillMaxWidth(), label = { Text("字段内容") }); Row(verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = { onUpdateField(index, field.copy(sensitive = !field.sensitive)) }) { Icon(if (field.sensitive) Icons.Default.VisibilityOff else Icons.Default.Visibility, "切换敏感字段") }; Text(if (field.sensitive) "敏感字段：详情页默认隐藏" else "普通字段", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall); IconButton(onClick = { onRemoveField(index) }) { Icon(Icons.Default.Delete, "删除此字段") } } } } }
@Composable private fun EditorSectionCard(title: String, titleAction: @Composable (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) { Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); titleAction?.invoke() }; content() } } }
@Composable private fun CheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) { Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked, onCheckedChange); Text(label, Modifier.padding(start = 8.dp)) } }
