package com.example.any_recording.ui.record

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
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
import com.example.any_recording.data.RichTextImages
import com.example.any_recording.data.RichTextSpanEditor
import com.example.any_recording.data.RichTextValidator
import com.example.any_recording.data.SpanProperty
import com.example.any_recording.data.applyRichTextValueChange
import com.example.any_recording.ui.home.SafeImagePreview

/** Commands dispatched from the editor's icon-only toolbars to the currently focused text block. */
enum class RichTextEditorCommand {
    BOLD, ITALIC, UNDERLINE, COLOR, LINK, CLEAR_FORMAT,
    PARAGRAPH, TITLE, SUBHEADING, ORDERED_LIST, UNORDERED_LIST, QUOTE, CODE, TABLE,
    INSERT_PARAGRAPH, DELETE_BLOCK, MOVE_BLOCK_UP, MOVE_BLOCK_DOWN, IMAGE_ACTIONS
}

/**
 * Renders the persisted block document as one quiet, continuous writing surface.
 * Block boundaries remain internal so mixed paragraphs and local image blocks keep their order.
 */
@Composable
fun RichTextDocumentEditor(
    document: RichTextDocument,
    onChange: (RichTextDocument) -> Unit,
    onPickImagesAfter: (Int) -> Unit,
    command: RichTextEditorCommand?,
    commandVersion: Int,
    onCommandConsumed: () -> Unit,
    onImagePreview: (String) -> Unit,
) {
    val blocks = document.normalized().blocks
    var focusedIndex by remember(document) { mutableStateOf(blocks.indexOfFirst { it.type != RichTextBlockType.IMAGE }.coerceAtLeast(0)) }
    var linkDialog by remember { mutableStateOf(false) }
    var colorDialog by remember { mutableStateOf(false) }
    var dialogValue by remember { mutableStateOf("") }
    var imageActionsIndex by remember { mutableStateOf<Int?>(null) }

    fun update(blockIndex: Int, next: RichTextBlock) {
        onChange(document.copy(blocks = blocks.toMutableList().apply { set(blockIndex, next) }).normalized())
    }
    fun updateBlocks(next: List<RichTextBlock>) = onChange(document.copy(blocks = next).normalized())
    fun focusedTextIndex(): Int = focusedIndex.coerceIn(0, blocks.lastIndex).takeIf { blocks[it].type != RichTextBlockType.IMAGE }
        ?: blocks.indexOfFirst { it.type != RichTextBlockType.IMAGE }.takeIf { it >= 0 } ?: 0

    LaunchedEffect(commandVersion) {
        val currentCommand = command ?: return@LaunchedEffect
        val index = focusedTextIndex()
        val block = blocks.getOrNull(index)
        if (block != null && block.type != RichTextBlockType.IMAGE) {
            when (currentCommand) {
                RichTextEditorCommand.BOLD -> update(index, RichTextSpanEditor.toggle(block, 0, block.text.length, SpanProperty.BOLD))
                RichTextEditorCommand.ITALIC -> update(index, RichTextSpanEditor.toggle(block, 0, block.text.length, SpanProperty.ITALIC))
                RichTextEditorCommand.UNDERLINE -> update(index, RichTextSpanEditor.toggle(block, 0, block.text.length, SpanProperty.UNDERLINE))
                RichTextEditorCommand.CLEAR_FORMAT -> update(index, RichTextSpanEditor.clear(block, 0, block.text.length))
                RichTextEditorCommand.COLOR -> { dialogValue = block.spans.firstOrNull()?.color.orEmpty(); colorDialog = true }
                RichTextEditorCommand.LINK -> { dialogValue = block.spans.firstOrNull()?.link.orEmpty(); linkDialog = true }
                RichTextEditorCommand.INSERT_PARAGRAPH -> updateBlocks(blocks.toMutableList().apply { add(index + 1, RichTextBlock()) })
                RichTextEditorCommand.DELETE_BLOCK -> if (blocks.size > 1) updateBlocks(blocks.toMutableList().apply { removeAt(index) })
                RichTextEditorCommand.MOVE_BLOCK_UP -> if (index > 0) updateBlocks(blocks.toMutableList().apply { add(index - 1, removeAt(index)) })
                RichTextEditorCommand.MOVE_BLOCK_DOWN -> if (index < blocks.lastIndex) updateBlocks(blocks.toMutableList().apply { add(index + 1, removeAt(index)) })
                RichTextEditorCommand.IMAGE_ACTIONS -> imageActionsIndex = index
                else -> currentCommand.blockTypeOrNull()?.let { update(index, block.copy(type = it)) }
            }
        }
        onCommandConsumed()
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        blocks.forEachIndexed { index, block ->
            if (block.type == RichTextBlockType.IMAGE) {
                block.imageUri?.let { uri ->
                    SafeImagePreview(
                        imageUri = uri,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = 320.dp)
                            .clickable { onImagePreview(uri) },
                    )
                }
            } else {
                ContinuousTextBlock(
                    block = block,
                    onFocus = { focusedIndex = index },
                    onChange = { changed -> update(index, changed) },
                )
            }
        }
    }

    if (linkDialog) {
        AlertDialog(
            onDismissRequest = { linkDialog = false },
            title = { Text("设置链接") },
            text = { OutlinedTextField(dialogValue, { dialogValue = it }, label = { Text("http(s)://…") }, singleLine = true) },
            confirmButton = { TextButton(onClick = {
                val index = focusedTextIndex()
                blocks.getOrNull(index)?.let { block ->
                    if (RichTextValidator.isSafeLink(dialogValue)) update(index, RichTextSpanEditor.setLink(block, 0, block.text.length, dialogValue))
                }
                linkDialog = false
            }) { Text("应用") } },
            dismissButton = { TextButton(onClick = { linkDialog = false }) { Text("取消") } },
        )
    }
    if (colorDialog) {
        AlertDialog(
            onDismissRequest = { colorDialog = false },
            title = { Text("设置文字颜色") },
            text = { OutlinedTextField(dialogValue, { dialogValue = it }, label = { Text("#RRGGBB") }, singleLine = true) },
            confirmButton = { TextButton(onClick = {
                val index = focusedTextIndex()
                blocks.getOrNull(index)?.let { block ->
                    if (RichTextValidator.isSafeColor(dialogValue)) update(index, RichTextSpanEditor.setColor(block, 0, block.text.length, dialogValue))
                }
                colorDialog = false
            }) { Text("应用") } },
            dismissButton = { TextButton(onClick = { colorDialog = false }) { Text("取消") } },
        )
    }
    imageActionsIndex?.let { textIndex ->
        AlertDialog(
            onDismissRequest = { imageActionsIndex = null },
            title = { Text("图片与段落") },
            text = { Text("图片会插入当前段落之后。可在此删除或调整当前段落的位置，不会改变已保存的富文本格式。") },
            confirmButton = { TextButton(onClick = { onPickImagesAfter(textIndex); imageActionsIndex = null }) { Text("插入图片") } },
            dismissButton = { TextButton(onClick = { imageActionsIndex = null }) { Text("关闭") } },
        )
    }
}

@Composable
private fun ContinuousTextBlock(block: RichTextBlock, onFocus: () -> Unit, onChange: (RichTextBlock) -> Unit) {
    var value by remember(block.text) { mutableStateOf(TextFieldValue(block.text)) }
    LaunchedEffect(block.text) {
        if (value.text != block.text) value = value.copy(text = block.text)
    }
    BasicTextField(
        value = value,
        onValueChange = { changed ->
            value = changed
            onChange(applyRichTextValueChange(block, block.text, changed.text))
        },
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        textStyle = blockTextStyle(block),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        visualTransformation = DocumentVisualTransformation(block),
        decorationBox = { inner -> Box(Modifier.fillMaxWidth().clickable(onClick = onFocus)) {
            if (value.text.isEmpty()) Text("开始记录…", style = blockTextStyle(block), color = MaterialTheme.colorScheme.onSurfaceVariant)
            inner()
        } },
    )
}

@Composable
private fun blockTextStyle(block: RichTextBlock) = when (block.type) {
    RichTextBlockType.TITLE -> MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
    RichTextBlockType.SUBHEADING -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
    RichTextBlockType.QUOTE -> MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic)
    RichTextBlockType.CODE -> MaterialTheme.typography.bodyMedium
    else -> MaterialTheme.typography.bodyLarge
}.copy(
    color = MaterialTheme.colorScheme.onSurface,
    textAlign = when (block.alignment) {
        RichTextAlignment.START -> TextAlign.Start
        RichTextAlignment.CENTER -> TextAlign.Center
        RichTextAlignment.END -> TextAlign.End
    },
)

private class DocumentVisualTransformation(private val block: RichTextBlock) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText = TransformedText(
        AnnotatedString.Builder(text.text).apply {
            block.spans.forEach { span ->
                addStyle(
                    SpanStyle(
                        fontWeight = if (span.bold) FontWeight.Bold else null,
                        fontStyle = if (span.italic) FontStyle.Italic else null,
                        textDecoration = if (span.underline || span.link != null) TextDecoration.Underline else null,
                        color = span.color?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() } ?: Color.Unspecified,
                    ),
                    span.start.coerceIn(0, text.length),
                    span.end.coerceIn(0, text.length),
                )
            }
        }.toAnnotatedString(),
        OffsetMapping.Identity,
    )
}

private fun RichTextEditorCommand.blockTypeOrNull(): RichTextBlockType? = when (this) {
    RichTextEditorCommand.PARAGRAPH -> RichTextBlockType.PARAGRAPH
    RichTextEditorCommand.TITLE -> RichTextBlockType.TITLE
    RichTextEditorCommand.SUBHEADING -> RichTextBlockType.SUBHEADING
    RichTextEditorCommand.ORDERED_LIST -> RichTextBlockType.ORDERED_LIST
    RichTextEditorCommand.UNORDERED_LIST -> RichTextBlockType.UNORDERED_LIST
    RichTextEditorCommand.QUOTE -> RichTextBlockType.QUOTE
    RichTextEditorCommand.CODE -> RichTextBlockType.CODE
    RichTextEditorCommand.TABLE -> RichTextBlockType.TABLE
    else -> null
}
