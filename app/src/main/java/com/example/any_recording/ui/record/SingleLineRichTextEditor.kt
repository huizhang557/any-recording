package com.example.any_recording.ui.record

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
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
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material.icons.filled.InsertLink
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import com.example.any_recording.ui.common.AppIconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.RichTextAlignment
import com.example.any_recording.data.RichTextBlock
import com.example.any_recording.data.RichTextBlockType
import com.example.any_recording.data.RichTextDocument
import com.example.any_recording.data.RichTextSpan
import com.example.any_recording.data.RichTextSpanEditor
import com.example.any_recording.data.RichTextValidator
import com.example.any_recording.data.applyRichTextValueChange
import com.example.any_recording.data.replaceRichTextRange

private enum class EditorToolbar { DEFAULT, TEXT, LAYOUT }

@Composable
fun SingleLineRichTextEditor(
    document: RichTextDocument,
    onChange: (RichTextDocument) -> Unit,
    onPickImage: () -> Unit,
    hasImage: Boolean,
    canAddImage: Boolean = true,
    onRemoveImage: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = remember(context) { context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }
    val singleBlock = document.asSingleEditableBlock().blocks.single()
    var fieldValue by remember { mutableStateOf(TextFieldValue(singleBlock.text)) }
    var toolbar by remember { mutableStateOf(EditorToolbar.DEFAULT) }
    var linkDialog by remember { mutableStateOf(false) }
    var colorDialog by remember { mutableStateOf(false) }
    var clearDialog by remember { mutableStateOf(false) }
    var inputValue by remember { mutableStateOf("") }
    var lastSelection by remember { mutableStateOf(TextRange.Zero) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(singleBlock.text) {
        if (fieldValue.text != singleBlock.text) fieldValue = fieldValue.copy(text = singleBlock.text, selection = fieldValue.selection.coerceIn(0, singleBlock.text.length))
    }

    fun updateBlock(block: RichTextBlock) = onChange(RichTextDocument(blocks = listOf(block)).normalized())
    fun replaceSelection(replacement: String) {
        val updated = replaceRichTextRange(singleBlock, fieldValue.selection.start, fieldValue.selection.end, replacement)
        val cursor = minOf(fieldValue.selection.start, fieldValue.selection.end) + replacement.length
        fieldValue = TextFieldValue(updated.text, TextRange(cursor))
        updateBlock(updated)
    }
    fun selectedRange(): TextRange = (lastSelection.takeIf { !it.collapsed } ?: fieldValue.selection).coerceIn(0, singleBlock.text.length)
    fun updateSelectedSpan(transform: (RichTextSpan) -> RichTextSpan) {
        val selection = selectedRange(); val start = minOf(selection.start, selection.end); val end = maxOf(selection.start, selection.end)
        if (start >= end) return
        val next = (singleBlock.spans.firstOrNull { it.start <= start && it.end >= end } ?: RichTextSpan(start, end))
            .copy(start = start, end = end).let(transform).normalizedFor(singleBlock.text) ?: return
        updateBlock(singleBlock.copy(spans = (singleBlock.spans.filterNot { it.start < end && it.end > start } + next).sortedBy { it.start }))
    }
    fun copySelection(cut: Boolean) {
        if (fieldValue.selection.collapsed) return
        val start = minOf(fieldValue.selection.start, fieldValue.selection.end); val end = maxOf(fieldValue.selection.start, fieldValue.selection.end)
        clipboard.setPrimaryClip(sensitiveClip(fieldValue.text.substring(start, end)))
        if (cut) replaceSelection("")
    }

    val textStyle = when (singleBlock.type) {
        RichTextBlockType.TITLE -> MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
        RichTextBlockType.SUBHEADING -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
        else -> MaterialTheme.typography.bodyLarge
    }.copy(color = MaterialTheme.colorScheme.onSurface, textAlign = when (singleBlock.alignment) {
        RichTextAlignment.START -> TextAlign.Start; RichTextAlignment.CENTER -> TextAlign.Center; RichTextAlignment.END -> TextAlign.End
    })

    Column {
        Text("文本内容", style = MaterialTheme.typography.labelLarge)
        Surface(Modifier.fillMaxWidth(), RoundedCornerShape(8.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column {
                BasicTextField(
                    value = fieldValue,
                    onValueChange = { changed ->
                        fieldValue = changed
                        if (!changed.selection.collapsed) lastSelection = changed.selection
                        else if (lastSelection.collapsed.not()) lastSelection = lastSelection.coerceIn(0, changed.text.length)
                        // Use the incoming TextFieldValue directly. Reading fieldValue here can
                        // lag one composition behind during fast typing followed by Save.
                        val currentBlock = document.asSingleEditableBlock().blocks.single()
                        val updated = applyRichTextValueChange(currentBlock, currentBlock.text, changed.text)
                        updateBlock(updated)
                    },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 264.dp).padding(12.dp),
                    textStyle = textStyle,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    visualTransformation = RichTextVisualTransformation(singleBlock),
                    decorationBox = { inner -> Box { if (fieldValue.text.isEmpty()) Text("输入正文…", color = MaterialTheme.colorScheme.onSurfaceVariant, style = textStyle); inner() } }
                )
                Row(Modifier.fillMaxWidth().height(56.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.Start) {
                    when (toolbar) {
                        EditorToolbar.DEFAULT -> {
                            AppIconButton({ toolbar = EditorToolbar.TEXT }) { Icon(Icons.Default.Title, "文字样式") }
                            AppIconButton({ toolbar = EditorToolbar.LAYOUT }) { Icon(Icons.AutoMirrored.Filled.FormatIndentIncrease, "段落与列表") }
                            AppIconButton({ fieldValue = fieldValue.copy(selection = TextRange(0, fieldValue.text.length)) }) { Icon(Icons.Default.SelectAll, "全选文本") }
                            AppIconButton({ copySelection(true) }, enabled = !fieldValue.selection.collapsed) { Icon(Icons.Default.ContentCut, "剪切选区") }
                            AppIconButton({ copySelection(false) }, enabled = !fieldValue.selection.collapsed) { Icon(Icons.Default.ContentCopy, "复制选区") }
                            AppIconButton({ clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.let(::replaceSelection) }, enabled = clipboard.hasPrimaryClip()) { Icon(Icons.Default.ContentPaste, "粘贴纯文本") }
                            AppIconButton({ clearDialog = true }, enabled = fieldValue.text.isNotEmpty()) { Icon(Icons.Default.DeleteSweep, "清理文本") }
                            AppIconButton({ inputValue = selectedSpan(document, fieldValue)?.link.orEmpty(); linkDialog = true }) { Icon(Icons.Default.InsertLink, "链接") }
                            AppIconButton(onPickImage, enabled = canAddImage) { Icon(Icons.Default.AddPhotoAlternate, if (canAddImage) "选择图片" else "最多添加 9 张图片") }
                            if (hasImage) AppIconButton(onRemoveImage) { Icon(Icons.Default.ImageNotSupported, "删除图片") }
                        }
                        EditorToolbar.TEXT -> {
                            AppIconButton({ toolbar = EditorToolbar.DEFAULT }) { Icon(Icons.AutoMirrored.Filled.Undo, "返回") }
                            AppIconButton({ updateBlock(singleBlock.copy(type = RichTextBlockType.PARAGRAPH)) }) { Icon(Icons.AutoMirrored.Filled.FormatAlignLeft, "正文") }
                            AppIconButton({ updateBlock(singleBlock.copy(type = RichTextBlockType.TITLE)) }) { Icon(Icons.Default.Title, "一级标题") }
                            AppIconButton({ updateBlock(singleBlock.copy(type = RichTextBlockType.SUBHEADING)) }) { Icon(Icons.Default.Title, "二级标题") }
                            AppIconButton({ updateSelectedSpan { RichTextSpanEditor.toggle(singleBlock, selectedRange().start, selectedRange().end, com.example.any_recording.data.SpanProperty.BOLD).spans.firstOrNull { it.start <= selectedRange().start && it.end >= selectedRange().end } ?: it } }) { Icon(Icons.Default.FormatBold, "粗体") }
                            AppIconButton({ updateSelectedSpan { RichTextSpanEditor.toggle(singleBlock, selectedRange().start, selectedRange().end, com.example.any_recording.data.SpanProperty.ITALIC).spans.firstOrNull { it.start <= selectedRange().start && it.end >= selectedRange().end } ?: it } }) { Icon(Icons.Default.FormatItalic, "斜体") }
                            AppIconButton({ updateSelectedSpan { RichTextSpanEditor.toggle(singleBlock, selectedRange().start, selectedRange().end, com.example.any_recording.data.SpanProperty.UNDERLINE).spans.firstOrNull { it.start <= selectedRange().start && it.end >= selectedRange().end } ?: it } }) { Icon(Icons.Default.FormatUnderlined, "下划线") }
                            AppIconButton({ inputValue = selectedSpan(document, fieldValue)?.color.orEmpty(); colorDialog = true }) { Icon(Icons.Default.FormatColorText, "文字颜色") }
                        }
                        EditorToolbar.LAYOUT -> {
                            AppIconButton({ toolbar = EditorToolbar.DEFAULT }) { Icon(Icons.AutoMirrored.Filled.Undo, "返回") }
                            AppIconButton({ updateBlock(singleBlock.copy(type = RichTextBlockType.UNORDERED_LIST)) }) { Icon(Icons.Default.FormatListNumbered, "无序列表") }
                            AppIconButton({ updateBlock(singleBlock.copy(type = RichTextBlockType.ORDERED_LIST)) }) { Icon(Icons.Default.FormatListNumbered, "有序列表") }
                            AppIconButton({ updateBlock(singleBlock.copy(alignment = RichTextAlignment.START)) }) { Icon(Icons.AutoMirrored.Filled.FormatAlignLeft, "左对齐") }
                            AppIconButton({ updateBlock(singleBlock.copy(alignment = RichTextAlignment.CENTER)) }) { Icon(Icons.Default.FormatAlignCenter, "居中") }
                            AppIconButton({ updateBlock(singleBlock.copy(alignment = RichTextAlignment.END)) }) { Icon(Icons.AutoMirrored.Filled.FormatAlignRight, "右对齐") }
                        }
                    }
                }
            }
        }
        validationError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Text("格式会在编辑区域实时显示；链接编辑时仅显示样式。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (clearDialog) AlertDialog(onDismissRequest = { clearDialog = false }, title = { Text("清理全部文本？") }, text = { Text("将清空正文及文字格式，已添加图片不会删除。") }, confirmButton = { TextButton({ fieldValue = TextFieldValue(""); updateBlock(singleBlock.copy(text = "", spans = emptyList())); clearDialog = false }) { Text("清理") } }, dismissButton = { TextButton({ clearDialog = false }) { Text("取消") } })
    if (linkDialog) AlertDialog(onDismissRequest = { linkDialog = false }, title = { Text("设置链接") }, text = { OutlinedTextField(inputValue, { inputValue = it; validationError = null }, label = { Text("http(s)://…（留空移除）") }, singleLine = true, keyboardOptions = KeyboardOptions.Default) }, confirmButton = { TextButton({
        val selection = lastSelection.takeIf { it.start != it.end } ?: fieldValue.selection
        val block = document.asSingleEditableBlock().blocks.single()
        val link = inputValue.trim().ifBlank { null }
        if (link == null || RichTextValidator.isSafeLink(link)) {
            updateBlock(RichTextSpanEditor.setLink(block, selection.start, selection.end, link)); validationError = null; linkDialog = false
        } else validationError = "链接必须是有效的 http:// 或 https:// 地址"
    }) { Text("应用") } }, dismissButton = { TextButton({ linkDialog = false }) { Text("取消") } })
    if (colorDialog) AlertDialog(onDismissRequest = { colorDialog = false }, title = { Text("设置文字颜色") }, text = { OutlinedTextField(inputValue, { inputValue = it }, label = { Text("#RRGGBB") }, singleLine = true) }, confirmButton = { TextButton({ if (RichTextValidator.isSafeColor(inputValue)) updateSelectedSpan { it.copy(color = inputValue) }; colorDialog = false }) { Text("应用") } }, dismissButton = { TextButton({ colorDialog = false }) { Text("取消") } })
}

private class RichTextVisualTransformation(private val block: RichTextBlock) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText = TransformedText(buildAnnotatedString {
        append(text.text)
        block.spans.forEach { span ->
            val start = span.start.coerceIn(0, text.length); val end = span.end.coerceIn(start, text.length)
            addStyle(SpanStyle(fontWeight = if (span.bold) FontWeight.Bold else null, fontStyle = if (span.italic) FontStyle.Italic else null, textDecoration = if (span.underline || span.link != null) TextDecoration.Underline else null, color = span.color?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() } ?: Color.Unspecified), start, end)
        }
    }, OffsetMapping.Identity)
}

private fun sensitiveClip(text: String): ClipData = ClipData.newPlainText("便签内容", text).also { clip ->
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
}

private fun selectedSpan(document: RichTextDocument, value: TextFieldValue): RichTextSpan? {
    val start = minOf(value.selection.start, value.selection.end); val end = maxOf(value.selection.start, value.selection.end)
    return if (start < end) document.asSingleEditableBlock().blocks.single().spans.firstOrNull { it.start <= start && it.end >= end } else null
}
private fun TextRange.coerceIn(min: Int, max: Int): TextRange = TextRange(start.coerceIn(min, max), end.coerceIn(min, max))
