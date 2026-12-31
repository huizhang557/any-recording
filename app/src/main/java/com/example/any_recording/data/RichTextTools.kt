package com.example.any_recording.data

/** Immutable document undo/redo state, bounded to prevent unbounded editor memory use. */
data class RichTextHistory(
    val current: RichTextDocument,
    val undo: List<RichTextDocument> = emptyList(),
    val redo: List<RichTextDocument> = emptyList()
) {
    val canUndo get() = undo.isNotEmpty()
    val canRedo get() = redo.isNotEmpty()
    fun record(next: RichTextDocument): RichTextHistory {
        val safe = next.normalized()
        if (safe == current.normalized()) return this
        return copy(current = safe, undo = (undo + current.normalized()).takeLast(MAX_STEPS), redo = emptyList())
    }
    fun undo(): RichTextHistory = undo.lastOrNull()?.let { copy(current = it, undo = undo.dropLast(1), redo = (redo + current).takeLast(MAX_STEPS)) } ?: this
    fun redo(): RichTextHistory = redo.lastOrNull()?.let { copy(current = it, redo = redo.dropLast(1), undo = (undo + current).takeLast(MAX_STEPS)) } ?: this
    companion object { const val MAX_STEPS = 50 }
}

/** Range formatting that preserves non-overlapping portions of existing spans. */
object RichTextSpanEditor {
    fun toggle(block: RichTextBlock, start: Int, end: Int, property: SpanProperty): RichTextBlock {
        val range = block.safeRange(start, end) ?: return block
        val enabled = !isFullyEnabled(block, range.first, range.second, property)
        return replaceProperty(block, range.first, range.second, property, if (enabled) true else false)
    }
    fun clear(block: RichTextBlock, start: Int, end: Int): RichTextBlock {
        val range = block.safeRange(start, end) ?: return block
        return block.copy(spans = split(block, range.first, range.second) { it.copy(bold = false, italic = false, underline = false, color = null, link = null) }).normalized()
    }
    fun setLink(block: RichTextBlock, start: Int, end: Int, link: String?): RichTextBlock = setValue(block, start, end, SpanProperty.LINK, link)
    fun setColor(block: RichTextBlock, start: Int, end: Int, color: String?): RichTextBlock = setValue(block, start, end, SpanProperty.COLOR, color)

    private fun replaceProperty(block: RichTextBlock, start: Int, end: Int, property: SpanProperty, value: Boolean): RichTextBlock =
        block.copy(spans = split(block, start, end) { span -> when (property) { SpanProperty.BOLD -> span.copy(bold = value); SpanProperty.ITALIC -> span.copy(italic = value); SpanProperty.UNDERLINE -> span.copy(underline = value); else -> span } }).normalized()
    private fun setValue(block: RichTextBlock, start: Int, end: Int, property: SpanProperty, value: String?): RichTextBlock {
        val range = block.safeRange(start, end) ?: return block
        return block.copy(spans = split(block, range.first, range.second) { span -> when (property) { SpanProperty.LINK -> span.copy(link = value); SpanProperty.COLOR -> span.copy(color = value); else -> span } }).normalized()
    }
    private fun isFullyEnabled(block: RichTextBlock, start: Int, end: Int, property: SpanProperty): Boolean {
        var cursor = start
        block.spans.filter { it.end > start && it.start < end }.sortedBy { it.start }.forEach { span ->
            if (span.start > cursor || !property.enabled(span)) return false
            cursor = maxOf(cursor, span.end.coerceAtMost(end))
        }
        return cursor >= end
    }
    private fun split(block: RichTextBlock, start: Int, end: Int, transform: (RichTextSpan) -> RichTextSpan): List<RichTextSpan> {
        val result = mutableListOf<RichTextSpan>()
        block.spans.forEach { span ->
            if (span.end <= start || span.start >= end) result += span
            else {
                if (span.start < start) result += span.copy(end = start)
                val middle = transform(span.copy(start = maxOf(span.start, start), end = minOf(span.end, end))).normalizedFor(block.text)
                if (middle != null) result += middle
                if (span.end > end) result += span.copy(start = end)
            }
        }
        // A property can be applied to previously unstyled text; inherit no other attributes there.
        if (result.none { it.start <= start && it.end >= end && transform(RichTextSpan(start, end)).normalizedFor(block.text) != null }) {
            transform(RichTextSpan(start, end)).normalizedFor(block.text)?.let(result::add)
        }
        return result.sortedWith(compareBy(RichTextSpan::start, RichTextSpan::end))
    }
    private fun RichTextBlock.safeRange(start: Int, end: Int): Pair<Int, Int>? { val a = minOf(start, end).coerceIn(0, text.length); val b = maxOf(start, end).coerceIn(0, text.length); return if (a < b) a to b else null }
}
enum class SpanProperty { BOLD, ITALIC, UNDERLINE, COLOR, LINK; fun enabled(span: RichTextSpan): Boolean = when (this) { BOLD -> span.bold; ITALIC -> span.italic; UNDERLINE -> span.underline; COLOR -> span.color != null; LINK -> span.link != null } }

data class RichTextMatch(val blockIndex: Int, val start: Int, val end: Int)
object RichTextSearch {
    fun find(document: RichTextDocument, query: String, caseSensitive: Boolean = false): List<RichTextMatch> {
        if (query.isEmpty()) return emptyList()
        return document.blocks.flatMapIndexed { blockIndex, block ->
            val haystack = if (caseSensitive) block.text else block.text.lowercase()
            val needle = if (caseSensitive) query else query.lowercase()
            buildList { var from = 0; while (true) { val index = haystack.indexOf(needle, from); if (index < 0) break; add(RichTextMatch(blockIndex, index, index + needle.length)); from = index + needle.length } }
        }
    }
    fun replace(document: RichTextDocument, match: RichTextMatch, replacement: String): RichTextDocument {
        val block = document.blocks.getOrNull(match.blockIndex) ?: return document
        return document.copy(blocks = document.blocks.toMutableList().apply { set(match.blockIndex, replaceRichTextRange(block, match.start, match.end, replacement)) }).normalized()
    }
    fun replaceAll(document: RichTextDocument, query: String, replacement: String, caseSensitive: Boolean = false): RichTextDocument {
        var result = document
        find(document, query, caseSensitive).groupBy { it.blockIndex }.toSortedMap().forEach { (index, matches) -> matches.asReversed().forEach { result = replace(result, it, replacement) } }
        return result
    }
}

/** Restricted local text interchange. It emits only safe tags and ignores scripts, styles and unknown tags on import. */
object RichTextInterchangeCodec {
    fun toMarkdown(document: RichTextDocument): String = document.normalized().blocks.joinToString("\n") { block ->
        val text = markdownSpans(block)
        when (block.type) { RichTextBlockType.TITLE -> "# $text"; RichTextBlockType.SUBHEADING -> "## $text"; RichTextBlockType.ORDERED_LIST -> "1. $text"; RichTextBlockType.UNORDERED_LIST -> "- $text"; RichTextBlockType.QUOTE -> "> $text"; RichTextBlockType.CODE -> "```\n$text\n```"; RichTextBlockType.TABLE -> text; else -> text }
    }
    fun fromMarkdown(input: String): RichTextDocument {
        val lines = input.replace("\r\n", "\n").lines(); val blocks = mutableListOf<RichTextBlock>(); var code = false; val codeLines = mutableListOf<String>()
        fun add(text: String, type: RichTextBlockType) { blocks += RichTextBlock(text, type) }
        lines.forEach { line ->
            if (line.trim() == "```") { if (code) { add(codeLines.joinToString("\n"), RichTextBlockType.CODE); codeLines.clear() }; code = !code }
            else if (code) codeLines += line
            else when { line.startsWith("# ") -> add(line.drop(2), RichTextBlockType.TITLE); line.startsWith("## ") -> add(line.drop(3), RichTextBlockType.SUBHEADING); line.startsWith("> ") -> add(line.drop(2), RichTextBlockType.QUOTE); line.startsWith("- ") -> add(line.drop(2), RichTextBlockType.UNORDERED_LIST); Regex("^\\d+\\. ").containsMatchIn(line) -> add(line.replaceFirst(Regex("^\\d+\\. "), ""), RichTextBlockType.ORDERED_LIST); line.contains('|') -> add(line, RichTextBlockType.TABLE); else -> add(line, RichTextBlockType.PARAGRAPH) }
        }; if (codeLines.isNotEmpty()) add(codeLines.joinToString("\n"), RichTextBlockType.CODE); return RichTextDocument(blocks = blocks).normalized()
    }
    fun toHtml(document: RichTextDocument): String = document.normalized().blocks.joinToString("") { block ->
        val tag = when (block.type) { RichTextBlockType.TITLE -> "h1"; RichTextBlockType.SUBHEADING -> "h2"; RichTextBlockType.ORDERED_LIST -> "li"; RichTextBlockType.UNORDERED_LIST -> "li"; RichTextBlockType.QUOTE -> "blockquote"; RichTextBlockType.CODE -> "pre"; RichTextBlockType.TABLE -> "table"; else -> "p" }
        "<$tag>${htmlSpans(block)}</$tag>"
    }
    fun fromHtml(input: String): RichTextDocument {
        val safe = input.replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), "")
        val tag = Regex("(?is)<(h1|h2|p|li|blockquote|pre|td)[^>]*>(.*?)</\\1>")
        val blocks = tag.findAll(safe).map { match -> val type = when (match.groupValues[1].lowercase()) { "h1" -> RichTextBlockType.TITLE; "h2" -> RichTextBlockType.SUBHEADING; "li" -> RichTextBlockType.UNORDERED_LIST; "blockquote" -> RichTextBlockType.QUOTE; "pre" -> RichTextBlockType.CODE; "td" -> RichTextBlockType.TABLE; else -> RichTextBlockType.PARAGRAPH }; RichTextBlock(stripTags(match.groupValues[2]), type) }.toList()
        return RichTextDocument(blocks = if (blocks.isEmpty()) listOf(RichTextBlock(stripTags(safe))) else blocks).normalized()
    }
    private fun markdownSpans(block: RichTextBlock): String = block.text
    private fun htmlSpans(block: RichTextBlock): String = escape(block.text)
    private fun stripTags(value: String): String = value.replace(Regex("(?is)<br\\s*/?>"), "\n").replace(Regex("(?is)<[^>]+>"), "").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
    private fun escape(value: String): String = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}

object NoteMarkdownCodec {
    fun encode(
        record: Record,
        fields: List<RecordField>,
        imageUris: List<String>,
        folderName: String? = null,
        imageReferences: List<String?>? = null,
    ): String {
        val document = RichTextJsonCodec.decodeOrPlainText(record.richTextJson, record.note)
        val output = mutableListOf<String>()
        output += "# ${escape(record.title.ifBlank { "无标题便签" })}"
        folderName?.takeIf { it.isNotBlank() }?.let { output += "- 文件夹：${escape(it)}" }
        output += "- 类型：${escape(record.type)}"
        output += "- 待办：${if (record.isTodo) if (record.todoCompleted) "已完成" else "未完成" else "否"}"
        if (record.dueAt != null) output += "- 提醒：${if (record.reminderEnabled) "已设置（${record.dueAt}）" else "未启用" }"
        output += ""
        val text = RichTextInterchangeCodec.toMarkdown(document)
            .lineSequence()
            .filterNot { it.startsWith("![") }
            .joinToString("\n") { escape(it) }
        if (text.isNotBlank()) output += text
        imageUris.forEachIndexed { index, _ ->
            val reference = imageReferences?.getOrNull(index)
            output += reference?.let { "![图片 ${index + 1}](${escapeLink(it)})" }
                ?: "[图片 ${index + 1}：图片文件未包含在本次文本分享中]"
        }
        if (fields.isNotEmpty()) {
            output += ""
            output += "## 自定义字段"
            fields.forEach { field ->
                val value = if (field.sensitive) "（敏感字段未分享）" else escape(field.fieldValue)
                output += "- ${escape(field.fieldKey)}：$value"
            }
        }
        return output.joinToString("\n").trim() + "\n"
    }

    private fun escape(value: String): String = value.replace(Regex("([\\\\`*_{}\\[\\]()#+.!|<>~-])"), "\\\\$1")
    private fun escapeLink(value: String): String = value.replace("\\", "%5C").replace(" ", "%20").replace(")", "%29").replace("(", "%28")
}
