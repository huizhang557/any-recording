package com.example.any_recording.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordField
import com.example.any_recording.data.RichTextAlignment
import com.example.any_recording.data.RichTextBlock
import com.example.any_recording.data.RichTextBlockType
import com.example.any_recording.data.RichTextJsonCodec
import com.example.any_recording.ui.theme.recordBackgroundColor
import com.example.any_recording.ui.home.formatRecordDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteDetailScreen(record: Record, fields: List<RecordField>, onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onTogglePinned: () -> Unit) {
    val visibleFields = remember { mutableStateMapOf<Long, Boolean>() }
    Scaffold(topBar = { TopAppBar(title = { Text("便签详情") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } }, actions = { IconButton(onClick = onTogglePinned) { Icon(Icons.Default.PushPin, if (record.pinned) "取消置顶" else "置顶便签", tint = if (record.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }; IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "编辑便签") }; IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "删除便签") } }) }) { paddingValues ->
        Column(Modifier.fillMaxSize().padding(paddingValues).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NoteContentCard(record); NoteMetadataCard(record); if (fields.isNotEmpty()) CustomFieldsCard(fields, visibleFields)
        }
    }
}

@Composable private fun NoteContentCard(record: Record) { Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = recordBackgroundColor(record.backgroundColorId))) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(record.title.ifBlank { "无标题便签" }, style = MaterialTheme.typography.headlineSmall)
    Text("更新于 ${formatRecordDate(record.updatedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    record.imageUri?.let { SafeImagePreview(it, Modifier.fillMaxWidth().height(220.dp)) }
    val document = RichTextJsonCodec.decodeOrPlainText(record.richTextJson, record.note)
    if (document.plainText().isNotBlank()) {
        HorizontalDivider()
        var orderedListNumber = 0
        document.blocks.forEach { block ->
            val prefix = when (block.type) {
                RichTextBlockType.ORDERED_LIST -> "${++orderedListNumber}. "
                RichTextBlockType.UNORDERED_LIST -> {
                    orderedListNumber = 0
                    "• "
                }
                else -> {
                    orderedListNumber = 0
                    ""
                }
            }
            RichTextBlockContent(block, prefix)
        }
    }
} } }

@Composable private fun RichTextBlockContent(block: RichTextBlock, prefix: String = "") {
    val context = LocalContext.current
    val rendered = richTextAnnotatedString(block)
    val text = buildAnnotatedString {
        append(prefix)
        append(rendered)
    }
    val textStyle = when (block.type) { RichTextBlockType.TITLE -> MaterialTheme.typography.headlineSmall; RichTextBlockType.SUBHEADING -> MaterialTheme.typography.titleMedium; else -> MaterialTheme.typography.bodyLarge }
    ClickableText(
        text = text,
        style = textStyle.copy(textAlign = when (block.alignment) { RichTextAlignment.START -> TextAlign.Start; RichTextAlignment.CENTER -> TextAlign.Center; RichTextAlignment.END -> TextAlign.End }),
        modifier = Modifier.fillMaxWidth(),
        onClick = { offset ->
            text.getStringAnnotations("url", offset, offset).firstOrNull()?.let { annotation ->
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(annotation.item))) }
            }
        }
    )
}

private fun richTextAnnotatedString(block: RichTextBlock): AnnotatedString = buildAnnotatedString {
    append(block.text)
    block.spans.forEach { span ->
        val start = span.start.coerceIn(0, block.text.length); val end = span.end.coerceIn(start, block.text.length)
        addStyle(SpanStyle(fontWeight = if (span.bold) FontWeight.Bold else null, fontStyle = if (span.italic) FontStyle.Italic else null, textDecoration = when { span.underline && span.link != null -> TextDecoration.combine(listOf(TextDecoration.Underline)); span.underline || span.link != null -> TextDecoration.Underline; else -> null }, color = span.color?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() } ?: Color.Unspecified), start, end)
        span.link?.let { addStringAnnotation("url", it, start, end) }
    }
}

@Composable private fun NoteMetadataCard(record: Record) { if (record.dueAt == null) return; Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) { Column { record.dueAt?.let { dueAt -> ListItem(headlineContent = { Text("到期时间") }, supportingContent = { Text(formatRecordDate(dueAt)) }, leadingContent = { Icon(Icons.Default.CalendarToday, "到期时间") }) } } } }
@Composable private fun CustomFieldsCard(fields: List<RecordField>, visibleFields: MutableMap<Long, Boolean>) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("自定义字段", style = MaterialTheme.typography.titleMedium); Card(Modifier.fillMaxWidth()) { Column { fields.forEachIndexed { index, field -> if (index > 0) HorizontalDivider(Modifier.padding(start = 16.dp)); val visible = visibleFields[field.id] == true; ListItem(headlineContent = { Text(field.fieldKey) }, supportingContent = { Text(if (field.sensitive && !visible) "••••••" else field.fieldValue) }, leadingContent = { Icon(Icons.Default.Info, "字段：${field.fieldKey}") }, trailingContent = if (field.sensitive) ({ IconButton(onClick = { visibleFields[field.id] = !visible }) { Icon(if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility, if (visible) "隐藏${field.fieldKey}" else "显示${field.fieldKey}") } }) else null) } } } } }
