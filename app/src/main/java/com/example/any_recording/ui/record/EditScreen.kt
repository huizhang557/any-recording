package com.example.any_recording.ui.record

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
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
import com.example.any_recording.ui.common.AppIconButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.AccessLock
import com.example.any_recording.data.Folder
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordField
import com.example.any_recording.data.RichTextDocument
import com.example.any_recording.data.RichTextImages
import com.example.any_recording.data.RichTextJsonCodec
import com.example.any_recording.ui.home.NewFolderDialog
import com.example.any_recording.ui.home.SafeImagePreview
import com.example.any_recording.ui.home.formatRecordDate
import java.util.Calendar

private data class EditableField(
    val key: String,
    val value: String,
    val sensitive: Boolean,
    val id: Long = 0,
)

private const val MAX_RECORD_IMAGES = 9

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(
    initial: Record,
    initialFields: List<RecordField>,
    initialImageUris: List<String>,
    folders: List<Folder>,
    selectedImageUris: List<String>,
    onPickImage: () -> Unit,
    onAddFolder: (String, String?, (Long) -> Unit) -> Unit,
    onSave: (Record, List<RecordField>, List<String>) -> Unit,
    saving: Boolean = false,
    onBack: () -> Unit,
) {
    var record by remember(initial.id) { mutableStateOf(initial) }
    var document by remember(initial.id) {
        mutableStateOf(editableTextDocument(initial))
    }
    val latestDocument = remember(initial.id) { mutableStateOf(editableTextDocument(initial)) }
    var recordEdited by remember(initial.id) { mutableStateOf(false) }
    val fields = remember(initial.id) { mutableStateListOf<EditableField>() }
    val imageUris = remember(initial.id) { mutableStateListOf<String>() }
    var imagesEdited by remember(initial.id) { mutableStateOf(false) }
    var fieldsEdited by remember(initial.id) { mutableStateOf(false) }
    var newlyAddedFieldIndex by remember(initial.id) { mutableStateOf<Int?>(null) }
    var foldersExpanded by remember { mutableStateOf(false) }
    var newFolderDialog by remember { mutableStateOf(false) }
    var lockEnabled by remember(initial.id) { mutableStateOf(initial.locked) }
    var lockPassword by remember(initial.id) { mutableStateOf("") }
    var lockConfirmation by remember(initial.id) { mutableStateOf("") }
    var lockValidationError by remember(initial.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val titleFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(initial.id) {
        if (com.example.any_recording.ui.common.FocusPolicy.shouldFocusNewEditor(initial.id)) {
            titleFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }
    val hasNoteContent = record.title.isNotBlank() || document.plainText().isNotBlank()
    val lockPasswordValid = !lockEnabled ||
        (initial.locked && lockPassword.isBlank()) ||
        (lockPassword.length >= 4 && lockPassword == lockConfirmation)
    val lockNeedsPassword = lockEnabled && !initial.locked && lockPassword.isBlank()

    LaunchedEffect(selectedImageUris) {
        val additions = selectedImageUris
            .filter { it !in imageUris }
            .take((MAX_RECORD_IMAGES - imageUris.size).coerceAtLeast(0))
        if (additions.isNotEmpty()) {
            imageUris.addAll(additions)
            imagesEdited = true
        }
    }
    LaunchedEffect(initial, initialImageUris) {
        if (!imagesEdited) {
            imageUris.clear()
            imageUris.addAll(
                RichTextImages.merge(
                    RichTextJsonCodec.decodeOrPlainText(initial.richTextJson, initial.note),
                    initialImageUris,
                ),
            )
        }
    }
    LaunchedEffect(initial) {
        if (!recordEdited) {
            record = initial
            document = editableTextDocument(initial)
            latestDocument.value = document
        }
    }
    LaunchedEffect(initialFields) {
        if (!fieldsEdited) {
            fields.clear()
            fields.addAll(initialFields.map { EditableField(it.fieldKey, it.fieldValue, it.sensitive, it.id) })
        }
    }

    fun updateRecord(updated: Record) {
        recordEdited = true
        record = updated
    }
    fun saveRecord() {
        if (!hasNoteContent || !lockPasswordValid || fields.any { it.key.isBlank() }) {
            lockValidationError = lockEnabled && !lockPasswordValid
            return
        }
        lockValidationError = false
        // The v1.5 editor persists exactly one editable text block. Image blocks from newer
        // records are represented only by record_images after opening this screen.
        val safeDocument = latestDocument.value.asSingleEditableBlock().normalized()
        val lockedRecord = when {
            !lockEnabled -> record.copy(locked = false, passwordSalt = null, passwordVerifier = null)
            lockPassword.isBlank() -> record
            else -> {
                val salt = AccessLock.salt()
                record.copy(
                    locked = true,
                    passwordSalt = salt,
                    passwordVerifier = AccessLock.verifier(lockPassword.toCharArray(), salt),
                )
            }
        }
        onSave(
            lockedRecord.copy(
                note = safeDocument.plainText(),
                richTextJson = RichTextJsonCodec.encode(safeDocument),
                imageUri = imageUris.firstOrNull(),
            ),
            fields.filter { it.key.isNotBlank() }.mapIndexed { index, field ->
                RecordField(field.id, record.id, field.key.trim(), field.value, field.sensitive, index)
            },
            imageUris.toList(),
        )
    }
    fun selectDateTime() {
        val calendar = Calendar.getInstance().apply { record.dueAt?.let(::setTimeInMillis) }
        DatePickerDialog(context, { _, year, month, day ->
            TimePickerDialog(context, { _, hour, minute ->
                updateRecord(
                    record.copy(
                        dueAt = Calendar.getInstance().apply {
                            set(year, month, day, hour, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }.timeInMillis,
                    ),
                )
            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (record.id == 0L) "新建便签" else "编辑便签") },
                navigationIcon = {
                    AppIconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回上一页")
                    }
                },
                actions = {
                    AppIconButton(
                        onClick = ::saveRecord,
                        enabled = !saving && hasNoteContent && fields.all { it.key.isNotBlank() },
                    ) {
                        Icon(Icons.Default.Save, "保存便签")
                    }
                },
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EditorSectionCard("内容") {
                OutlinedTextField(
                    value = record.title,
                    onValueChange = { updateRecord(record.copy(title = it)) },
                    modifier = Modifier.fillMaxWidth().focusRequester(titleFocusRequester),
                    label = { Text("标题") },
                    singleLine = true,
                )
                SingleLineRichTextEditor(
                    document = document,
                    onChange = {
                        val latest = it.asSingleEditableBlock()
                        document = latest
                        latestDocument.value = latest
                    },
                    onPickImage = onPickImage,
                    hasImage = imageUris.isNotEmpty(),
                    canAddImage = imageUris.size < MAX_RECORD_IMAGES,
                    onRemoveImage = {
                        imageUris.clear()
                        imagesEdited = true
                    },
                )
                if (imageUris.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        imageUris.forEach { imageUri ->
                            Box(
                                modifier = Modifier
                                    .size(180.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
                            ) {
                                SafeImagePreview(
                                    imageUri,
                                    Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                )
                                AppIconButton(
                                    onClick = {
                                        imageUris.remove(imageUri)
                                        imagesEdited = true
                                    },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(48.dp)
                                        .background(Color.Black.copy(alpha = 0.45f), CircleShape),
                                    contentDescription = "删除这张图片",
                                ) {
                                    Icon(Icons.Default.Delete, "删除这张图片", tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                            }
                        }
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (imageUris.size >= MAX_RECORD_IMAGES) {
                            "最多添加 $MAX_RECORD_IMAGES 张图片"
                        } else {
                            "已添加 ${imageUris.size}/$MAX_RECORD_IMAGES 张图片"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (imageUris.size >= MAX_RECORD_IMAGES) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        "照片不参与数据迁移",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            OrganizationSection(
                record = record,
                folders = folders,
                expanded = foldersExpanded,
                onExpandedChange = { foldersExpanded = it },
                onRecordChange = ::updateRecord,
                onSelectDateTime = ::selectDateTime,
                onAddFolder = { newFolderDialog = true },
            )
            AccessLockSection(
                lockEnabled = lockEnabled,
                onLockEnabledChange = { lockEnabled = it },
                password = lockPassword,
                onPasswordChange = { lockPassword = it },
                confirmation = lockConfirmation,
                onConfirmationChange = {
                    lockConfirmation = it
                    lockValidationError = false
                },
                hasExistingLock = initial.locked,
                validationError = lockValidationError,
                lockNeedsPassword = lockNeedsPassword,
            )
            CustomFieldsSection(
                fields = fields,
                autoFocusIndex = newlyAddedFieldIndex,
                onAddField = {
                    fieldsEdited = true
                    fields.add(EditableField("", "", false))
                    newlyAddedFieldIndex = fields.lastIndex
                },
                onUpdateField = { index, field ->
                    fieldsEdited = true
                    fields[index] = field
                },
                onRemoveField = { index ->
                    fieldsEdited = true
                    fields.removeAt(index)
                },
            )
        }
    }
    if (newFolderDialog) {
        NewFolderDialog(
            onDismiss = { newFolderDialog = false },
            onCreate = { name, password ->
                onAddFolder(name, password) { newId ->
                    updateRecord(record.copy(folderId = newId))
                    newFolderDialog = false
                }
            },
        )
    }
}

/** Drops newer visual blocks while retaining their text; their images become normal attachments. */
private fun editableTextDocument(record: Record): RichTextDocument =
    RichTextJsonCodec.decodeOrPlainText(record.richTextJson, record.note).asSingleEditableBlock()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrganizationSection(
    record: Record,
    folders: List<Folder>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onRecordChange: (Record) -> Unit,
    onSelectDateTime: () -> Unit,
    onAddFolder: () -> Unit,
) {
    EditorSectionCard("整理与提醒") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = onExpandedChange,
                modifier = Modifier.weight(1f),
            ) {
                OutlinedTextField(
                    value = folders.firstOrNull { it.id == record.folderId }?.name ?: "未分类",
                    onValueChange = {},
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    readOnly = true,
                    singleLine = true,
                    maxLines = 1,
                    label = { Text("文件夹") },
                    leadingIcon = { Icon(Icons.Default.Folder, "选择文件夹") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
                    DropdownMenuItem(
                        text = { Text("未分类") },
                        onClick = {
                            onRecordChange(record.copy(folderId = null))
                            onExpandedChange(false)
                        },
                    )
                    folders.forEach { folder ->
                        DropdownMenuItem(
                            text = { Text(folder.name, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                            onClick = {
                                onRecordChange(record.copy(folderId = folder.id))
                                onExpandedChange(false)
                            },
                        )
                    }
                }
            }
            androidx.compose.material3.FilledTonalIconButton(onClick = onAddFolder, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.Add, contentDescription = "新建文件夹", modifier = Modifier.size(24.dp))
            }
        }
        CheckRow("加入待办", record.isTodo) { onRecordChange(record.copy(isTodo = it)) }
        CheckRow("启用本地到期通知", record.reminderEnabled) {
            onRecordChange(record.copy(reminderEnabled = it))
        }
        FilledTonalButton(
            onClick = onSelectDateTime,
            enabled = record.reminderEnabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.CalendarToday, null)
            Text(
                record.dueAt?.let { "到期：${formatRecordDate(it)}" } ?: "选择日期和时间",
                Modifier.padding(start = 8.dp),
            )
        }
        if (record.reminderEnabled) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(0, 3, 7, 30).forEach { days ->
                    FilterChip(
                        selected = record.reminderOffsetDays == days,
                        onClick = { onRecordChange(record.copy(reminderOffsetDays = days)) },
                        label = { Text("提前 $days 天") },
                    )
                }
            }
        }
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
    lockNeedsPassword: Boolean,
) {
    EditorSectionCard("访问锁") {
        CheckRow("启用访问锁", lockEnabled, onLockEnabledChange)
        Text(
            "访问锁仅限制界面访问，数据库内容仍为明文，未加密。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (lockEnabled) {
            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (hasExistingLock) "新密码（留空保留原密码）" else "访问锁密码") },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                singleLine = true,
                isError = validationError && password.length < 4,
                supportingText = {
                    if (validationError && password.length < 4) {
                        Text("访问锁密码至少需要 4 位")
                    } else if (lockNeedsPassword) {
                        Text("勾选访问锁后必须设置至少 4 位密码才能保存")
                    }
                },
            )
            if (password.isNotBlank() || !hasExistingLock) {
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = onConfirmationChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("确认密码") },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    singleLine = true,
                    isError = validationError && password != confirmation,
                    supportingText = {
                        if (validationError && password != confirmation) {
                            Text("两次输入的密码不一致")
                        } else if (lockNeedsPassword) {
                            Text("请再次输入密码进行确认")
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun CustomFieldsSection(
    fields: List<EditableField>,
    autoFocusIndex: Int?,
    onAddField: () -> Unit,
    onUpdateField: (Int, EditableField) -> Unit,
    onRemoveField: (Int) -> Unit,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    EditorSectionCard(
        title = "自定义字段",
        titleAction = {
            AppIconButton(onClick = onAddField) { Icon(Icons.Default.Add, "添加自定义字段") }
        },
    ) {
        fields.forEachIndexed { index, field ->
            if (index > 0) HorizontalDivider()
            val fieldFocusRequester = remember(index) { FocusRequester() }
            LaunchedEffect(autoFocusIndex, index) {
                if (autoFocusIndex == index) {
                    fieldFocusRequester.requestFocus()
                    keyboardController?.show()
                }
            }
            OutlinedTextField(
                value = field.key,
                onValueChange = { onUpdateField(index, field.copy(key = it)) },
                modifier = Modifier.fillMaxWidth().focusRequester(fieldFocusRequester),
                label = { Text("字段名称") },
                singleLine = true,
            )
            OutlinedTextField(
                value = field.value,
                onValueChange = { onUpdateField(index, field.copy(value = it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("字段内容") },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconButton(onClick = { onUpdateField(index, field.copy(sensitive = !field.sensitive)) }) {
                    Icon(if (field.sensitive) Icons.Default.VisibilityOff else Icons.Default.Visibility, "切换敏感字段")
                }
                Text(if (field.sensitive) "敏感字段：详情页默认隐藏" else "普通字段", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                AppIconButton(onClick = { onRemoveField(index) }) { Icon(Icons.Default.Delete, "删除此字段") }
            }
        }
    }
}

@Composable
private fun EditorSectionCard(
    title: String,
    titleAction: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                titleAction?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun CheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, Modifier.padding(start = 8.dp))
    }
}
