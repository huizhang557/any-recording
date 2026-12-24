package com.example.any_recording.ui.record

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.InsertLink
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.RichTextAlignment
import com.example.any_recording.data.RichTextBlock
import com.example.any_recording.data.RichTextBlockType
import com.example.any_recording.data.RichTextDocument
import com.example.any_recording.data.RichTextSpan
import com.example.any_recording.data.RichTextValidator

private enum class EditorToolbar { DEFAULT, TEXT, LAYOUT }

@Composable
fun SingleLineRichTextEditor(
    document: RichTextDocument,
    onChange: (RichTextDocument) -> Unit,
    onPickImage: () -> Unit,
    hasImage: Boolean,
    onRemoveImage: () -> Unit
) {
    val singleBlock = remember(document) { document.asSingleEditableBlock().blocks.single() }
    var fieldValue by remember { mutableStateOf(TextFieldValue(singleBlock.text)) }
    var toolbar by remember { mutableStateOf(EditorToolbar.DEFAULT) }
    var linkDialog by remember { mutableStateOf(false) }
    var colorDialog by remember { mutableStateOf(false) }
    var inputValue by remember { mutableStateOf("") }

    LaunchedEffect(singleBlock.text) {
        if (fieldValue.text != singleBlock.text) {
            fieldValue = fieldValue.copy(text = singleBlock.text, selection = fieldValue.selection.coerceIn(0, singleBlock.text.length))
        }
    }

    fun updateBlock(block: RichTextBlock) {
        onChange(RichTextDocument(blocks = listOf(block)).normalized())
    }

    fun updateSelectedSpan(transform: (RichTextSpan) -> RichTextSpan) {
        val start = minOf(fieldValue.selection.start, fieldValue.selection.end)
        val end = maxOf(fieldValue.selection.start, fieldValue.selection.end)
        if (start >= end) return
        val currentBlock = document.asSingleEditableBlock().blocks.single()
        val nextSpan = (currentBlock.spans.firstOrNull { it.start <= start && it.end >= end }
            ?: RichTextSpan(start, end)).copy(start = start, end = end).let(transform)
            .normalizedFor(currentBlock.text) ?: return
        val retained = currentBlock.spans.filterNot { it.start < end && it.end > start }
        updateBlock(currentBlock.copy(spans = (retained + nextSpan).sortedBy { it.start }))
    }

    Column {
        Text("富文本正文", style = MaterialTheme.typography.labelLarge)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column {
                BasicTextField(
                    value = fieldValue,
                    onValueChange = { changed ->
                        fieldValue = changed
                        val current = document.asSingleEditableBlock().blocks.single()
                        updateBlock(current.copy(text = changed.text))
                    },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 132.dp).padding(12.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { innerTextField ->
                        Box {
                            if (fieldValue.text.isEmpty()) Text("输入正文…", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                            innerTextField()
                        }
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth().height(56.dp).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.Start
                ) {
                    when (toolbar) {
                        EditorToolbar.DEFAULT -> {
                            IconButton(onClick = { toolbar = EditorToolbar.TEXT }) { Icon(Icons.Default.Title, "文字样式") }
                            IconButton(onClick = { toolbar = EditorToolbar.LAYOUT }) { Icon(Icons.AutoMirrored.Filled.FormatIndentIncrease, "段落与列表") }
                            IconButton(onClick = { inputValue = selectedSpan(document, fieldValue)?.link.orEmpty(); linkDialog = true }) { Icon(Icons.Default.InsertLink, "链接") }
                            IconButton(onClick = onPickImage) { Icon(Icons.Default.AddPhotoAlternate, "选择图片") }
                            if (hasImage) IconButton(onClick = onRemoveImage) { Icon(Icons.Default.ImageNotSupported, "删除图片") }
                        }
                        EditorToolbar.TEXT -> {
                            IconButton(onClick = { toolbar = EditorToolbar.DEFAULT }) { Icon(Icons.AutoMirrored.Filled.Undo, "返回") }
                            IconButton(onClick = { updateBlock(document.asSingleEditableBlock().blocks.single().copy(type = RichTextBlockType.PARAGRAPH)) }) { Text("¶") }
                            IconButton(onClick = { updateBlock(document.asSingleEditableBlock().blocks.single().copy(type = RichTextBlockType.TITLE)) }) { Text("H1") }
                            IconButton(onClick = { updateBlock(document.asSingleEditableBlock().blocks.single().copy(type = RichTextBlockType.SUBHEADING)) }) { Text("H2") }
                            IconButton(onClick = { updateSelectedSpan { it.copy(bold = !it.bold) } }) { Icon(Icons.Default.FormatBold, "粗体") }
                            IconButton(onClick = { updateSelectedSpan { it.copy(italic = !it.italic) } }) { Icon(Icons.Default.FormatItalic, "斜体") }
                            IconButton(onClick = { updateSelectedSpan { it.copy(underline = !it.underline) } }) { Icon(Icons.Default.FormatUnderlined, "下划线") }
                            IconButton(onClick = { inputValue = selectedSpan(document, fieldValue)?.color.orEmpty(); colorDialog = true }) { Icon(Icons.Default.FormatColorText, "文字颜色") }
                        }
                        EditorToolbar.LAYOUT -> {
                            IconButton(onClick = { toolbar = EditorToolbar.DEFAULT }) { Icon(Icons.AutoMirrored.Filled.Undo, "返回") }
                            IconButton(onClick = { updateBlock(document.asSingleEditableBlock().blocks.single().copy(type = RichTextBlockType.UNORDERED_LIST)) }) { Text("•") }
                            IconButton(onClick = { updateBlock(document.asSingleEditableBlock().blocks.single().copy(type = RichTextBlockType.ORDERED_LIST)) }) { Icon(Icons.Default.FormatListNumbered, "有序列表") }
                            IconButton(onClick = { updateBlock(document.asSingleEditableBlock().blocks.single().copy(alignment = RichTextAlignment.START)) }) { Icon(Icons.AutoMirrored.Filled.FormatAlignLeft, "左对齐") }
                            IconButton(onClick = { updateBlock(document.asSingleEditableBlock().blocks.single().copy(alignment = RichTextAlignment.CENTER)) }) { Icon(Icons.Default.FormatAlignCenter, "居中") }
                            IconButton(onClick = { updateBlock(document.asSingleEditableBlock().blocks.single().copy(alignment = RichTextAlignment.END)) }) { Icon(Icons.AutoMirrored.Filled.FormatAlignRight, "右对齐") }
                        }
                    }
                }
            }
        }
        Text("格式信息会保存；编辑区以纯文本显示，不提供所见即所得预览。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (linkDialog) {
        AlertDialog(
            onDismissRequest = { linkDialog = false },
            title = { Text("设置链接") },
            text = { OutlinedTextField(inputValue, { inputValue = it }, label = { Text("http(s)://…") }, singleLine = true, keyboardOptions = KeyboardOptions.Default) },
            confirmButton = { TextButton(onClick = { if (RichTextValidator.isSafeLink(inputValue)) updateSelectedSpan { it.copy(link = inputValue) }; linkDialog = false }) { Text("应用") } },
            dismissButton = { TextButton(onClick = { linkDialog = false }) { Text("取消") } }
        )
    }
    if (colorDialog) {
        AlertDialog(
            onDismissRequest = { colorDialog = false },
            title = { Text("设置文字颜色") },
            text = { OutlinedTextField(inputValue, { inputValue = it }, label = { Text("#RRGGBB") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { if (RichTextValidator.isSafeColor(inputValue)) updateSelectedSpan { it.copy(color = inputValue) }; colorDialog = false }) { Text("应用") } },
            dismissButton = { TextButton(onClick = { colorDialog = false }) { Text("取消") } }
        )
    }
}

private fun selectedSpan(document: RichTextDocument, value: TextFieldValue): RichTextSpan? {
    val start = minOf(value.selection.start, value.selection.end)
    val end = maxOf(value.selection.start, value.selection.end)
    return if (start < end) document.asSingleEditableBlock().blocks.single().spans.firstOrNull { it.start <= start && it.end >= end } else null
}

private fun TextRange.coerceIn(min: Int, max: Int): TextRange = TextRange(start.coerceIn(min, max), end.coerceIn(min, max))
