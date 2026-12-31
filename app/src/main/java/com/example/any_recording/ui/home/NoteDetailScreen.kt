package com.example.any_recording.ui.home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.any_recording.data.NoteMarkdownZipExporter
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.example.any_recording.ui.common.AppIconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.any_recording.data.AppNoteQrCodec
import com.example.any_recording.data.QrImportLimitPreferences
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordField
import com.example.any_recording.data.RichTextAlignment
import com.example.any_recording.data.RichTextBlock
import com.example.any_recording.data.RichTextBlockType
import com.example.any_recording.data.RichTextImages
import com.example.any_recording.data.NoteMarkdownCodec
import com.example.any_recording.data.RichTextJsonCodec
import com.example.any_recording.ui.theme.recordBackgroundColor
import com.example.any_recording.ui.home.formatRecordDate
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteDetailScreen(record: Record, fields: List<RecordField>, imageUris: List<String>, folderName: String?, qrDefaultMaxImports: Int, onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val visibleFields = remember { mutableStateMapOf<Long, Boolean>() }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var shareMenuExpanded by remember { mutableStateOf(false) }
    var shareWarning by remember { mutableStateOf(false) }
    var qrContent by remember { mutableStateOf<String?>(null) }
    var selectedImageUri by remember { mutableStateOf<String?>(null) }
    val document = remember(record.richTextJson, record.note) {
        RichTextJsonCodec.decodeOrPlainText(record.richTextJson, record.note)
    }
    val viewerImageUris = remember(document, imageUris) {
        detailViewerImageUris(RichTextImages.blockUris(document), imageUris)
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("便签详情") },
                navigationIcon = { AppIconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = {
                    Box {
                        AppIconButton(onClick = { shareMenuExpanded = true }, contentDescription = "分享便签") { Icon(Icons.Default.Share, "分享便签") }
                        DropdownMenu(expanded = shareMenuExpanded, onDismissRequest = { shareMenuExpanded = false }) {
                            DropdownMenuItem(text = { Text("二维码分享") }, onClick = { shareMenuExpanded = false; shareWarning = true })
                            DropdownMenuItem(text = { Text("Markdown 分享") }, onClick = {
                            shareMenuExpanded = false
                            if (imageUris.isEmpty()) {
                                val markdown = NoteMarkdownCodec.encode(record, fields, imageUris, folderName)
                                val intent = Intent(Intent.ACTION_SEND).apply { type = "text/markdown"; putExtra(Intent.EXTRA_TEXT, markdown); putExtra(Intent.EXTRA_TITLE, record.title.ifBlank { "便签" }) }
                                runCatching { context.startActivity(Intent.createChooser(intent, "分享 Markdown")) }
                                    .onFailure { error -> coroutineScope.launch { snackbarHostState.showSnackbar(if (error is ActivityNotFoundException) "没有可用的分享应用" else "无法分享 Markdown") } }
                            } else {
                                coroutineScope.launch {
                                    runCatching {
                                        val zip = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            NoteMarkdownZipExporter(context).export(record, fields, imageUris, folderName)
                                        }
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", zip)
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/zip"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_TITLE, record.title.ifBlank { "便签" })
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "分享 Markdown ZIP"))
                                    }.onFailure { error -> snackbarHostState.showSnackbar(error.message ?: if (error is ActivityNotFoundException) "没有可用的分享应用" else "无法分享 Markdown ZIP") }
                                }
                            }
                            })
                        }
                    }
                    AppIconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "编辑便签") }
                    AppIconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "删除便签") }
                }
            )
        }
    ) { paddingValues ->
        Column(Modifier.fillMaxSize().padding(paddingValues).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NoteContentCard(record, imageUris, document, onImageClick = { selectedImageUri = it }); NoteMetadataCard(record); if (fields.isNotEmpty()) CustomFieldsCard(fields, visibleFields)
        }
    }
    if (shareWarning) AlertDialog(
        onDismissRequest = { shareWarning = false }, title = { Text("生成便签二维码？") },
        text = { Text("二维码包含完整便签、敏感字段和访问锁校验信息，任何获得二维码的人都可读取；图片不会传输。当前二维码在每台接收设备最多可成功导入 ${qrDefaultMaxImports.coerceIn(QrImportLimitPreferences.MIN_IMPORTS, QrImportLimitPreferences.MAX_IMPORTS)} 次。") },
        confirmButton = { TextButton(onClick = {
            shareWarning = false
            runCatching { AppNoteQrCodec.encode(AppNoteQrCodec.fromRecord(record, folderName, fields, qrDefaultMaxImports)) }
                .onSuccess { qrContent = it }
                .onFailure { coroutineScope.launch { snackbarHostState.showSnackbar(it.message ?: "内容过长，无法使用单个二维码分享") } }
        }) { Text("继续") } },
        dismissButton = { TextButton(onClick = { shareWarning = false }) { Text("取消") } }
    )
    qrContent?.let { encoded ->
        QrShareDialog(
            encoded = encoded,
            maxImports = qrDefaultMaxImports.coerceIn(QrImportLimitPreferences.MIN_IMPORTS, QrImportLimitPreferences.MAX_IMPORTS),
            onDismiss = { qrContent = null }
        )
    }
    selectedImageUri?.let { clickedUri ->
        FullScreenImageViewer(
            imageUris = viewerImageUris,
            initialPage = initialViewerPage(viewerImageUris, clickedUri),
            onDismiss = { selectedImageUri = null }
        )
    }
}

@Composable private fun NoteContentCard(record: Record, imageUris: List<String>, document: com.example.any_recording.data.RichTextDocument, onImageClick: (String) -> Unit) { Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = recordBackgroundColor(record.backgroundColorId))) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(record.title.ifBlank { "无标题便签" }, style = MaterialTheme.typography.headlineSmall)
    Text("更新于 ${formatRecordDate(record.updatedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val hasEmbeddedImages = RichTextImages.blockUris(document).isNotEmpty()
    if (imageUris.isNotEmpty() && !hasEmbeddedImages) {
        val pagerState = rememberPagerState(pageCount = { imageUris.size })
        Box(Modifier.fillMaxWidth()) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth().height(220.dp)) { page ->
                SafeImagePreview(imageUris[page], Modifier.fillMaxSize().clickable { onImageClick(imageUris[page]) }, expandable = false)
            }
            if (imageUris.size > 1) Text("${pagerState.currentPage + 1}/${imageUris.size}", modifier = Modifier.align(androidx.compose.ui.Alignment.BottomEnd).padding(8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
    if (document.blocks.any { it.type != RichTextBlockType.IMAGE || it.imageUri != null }) {
        HorizontalDivider()
        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                var orderedListNumber = 0
                document.blocks.forEach { block ->
                    if (block.type == RichTextBlockType.IMAGE) {
                        orderedListNumber = 0
                        block.imageUri?.let { imageUri ->
                            SafeImagePreview(imageUri, Modifier.fillMaxWidth().height(220.dp).clickable { onImageClick(imageUri) }, expandable = false)
                        }
                    } else {
                        val prefix = when (block.type) { RichTextBlockType.ORDERED_LIST -> "${++orderedListNumber}. "; RichTextBlockType.UNORDERED_LIST -> { orderedListNumber = 0; "• " }; else -> { orderedListNumber = 0; "" } }
                        RichTextBlockContent(block, prefix)
                    }
                }
            }
        }
    }
} } }

@Composable private fun RichTextBlockContent(block: RichTextBlock, prefix: String = "") {
    val context = LocalContext.current
    val rendered = richTextAnnotatedString(block)
    val text = buildAnnotatedString { append(prefix); append(rendered) }
    val textStyle = when (block.type) {
        RichTextBlockType.TITLE -> MaterialTheme.typography.headlineSmall
        RichTextBlockType.SUBHEADING -> MaterialTheme.typography.titleMedium
        RichTextBlockType.CODE, RichTextBlockType.TABLE -> MaterialTheme.typography.bodyMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        else -> MaterialTheme.typography.bodyLarge
    }
    val content: @Composable () -> Unit = {
        ClickableText(text = text, style = textStyle.copy(textAlign = when (block.alignment) { RichTextAlignment.START -> TextAlign.Start; RichTextAlignment.CENTER -> TextAlign.Center; RichTextAlignment.END -> TextAlign.End }), modifier = Modifier.fillMaxWidth().padding(8.dp), onClick = { offset -> text.getStringAnnotations("url", offset, offset).firstOrNull()?.let { annotation -> runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(annotation.item))) } } })
    }
    when (block.type) {
        RichTextBlockType.QUOTE -> Box(Modifier.fillMaxWidth().padding(start = 8.dp)) { androidx.compose.material3.VerticalDivider(Modifier.align(androidx.compose.ui.Alignment.CenterStart)); Box(Modifier.padding(start = 12.dp)) { content() } }
        RichTextBlockType.CODE -> androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) { content() }
        RichTextBlockType.TABLE -> androidx.compose.material3.Surface(border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) { content() }
        else -> content()
    }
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
@Composable private fun CustomFieldsCard(fields: List<RecordField>, visibleFields: MutableMap<Long, Boolean>) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("自定义字段", style = MaterialTheme.typography.titleMedium); Card(Modifier.fillMaxWidth()) { Column { fields.forEachIndexed { index, field -> if (index > 0) HorizontalDivider(Modifier.padding(start = 16.dp)); val visible = visibleFields[field.id] == true; ListItem(headlineContent = { Text(field.fieldKey) }, supportingContent = { SelectionContainer { Text(if (field.sensitive && !visible) "••••••" else field.fieldValue) } }, leadingContent = { Icon(Icons.Default.Info, "字段：${field.fieldKey}") }, trailingContent = if (field.sensitive) ({ AppIconButton(onClick = { visibleFields[field.id] = !visible }) { Icon(if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility, if (visible) "隐藏${field.fieldKey}" else "显示${field.fieldKey}") } }) else null) } } } } }
