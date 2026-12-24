package com.example.any_recording.data

/**
 * Versioned, deliberately limited rich-text format used for note bodies.
 * It is data only: no HTML is accepted or produced.
 */
data class RichTextDocument(
    val version: Int = CURRENT_VERSION,
    val blocks: List<RichTextBlock> = listOf(RichTextBlock())
) {
    fun plainText(): String = blocks.joinToString("\n") { it.text }

    fun normalized(): RichTextDocument = copy(
        version = CURRENT_VERSION,
        blocks = blocks.take(MAX_BLOCKS).map { it.normalized() }.ifEmpty { listOf(RichTextBlock()) }
    )

    /** Flattens legacy blocks without losing visible text; formatting is kept only for a single block. */
    fun asSingleEditableBlock(): RichTextDocument {
        val safe = normalized()
        if (safe.blocks.size == 1) return safe
        return RichTextDocument(blocks = listOf(RichTextBlock(text = safe.plainText().take(MAX_BLOCK_LENGTH))))
    }

    fun withSpan(start: Int, end: Int, transform: (RichTextSpan) -> RichTextSpan): RichTextDocument {
        val block = asSingleEditableBlock().blocks.single()
        if (start >= end || block.text.isEmpty()) return this
        val next = RichTextSpan(start, end).let(transform).normalizedFor(block.text) ?: return this
        val retained = block.spans.filterNot { it.start == next.start && it.end == next.end }
        return RichTextDocument(blocks = listOf(block.copy(spans = (retained + next).sortedBy { it.start })))
    }

    companion object {
        const val CURRENT_VERSION = 1
        const val MAX_BLOCKS = 100
        const val MAX_BLOCK_LENGTH = 10_000
        fun fromPlainText(text: String): RichTextDocument = RichTextDocument(
            blocks = text.split('\n').take(MAX_BLOCKS).map { RichTextBlock(text = it.take(MAX_BLOCK_LENGTH)) }
                .ifEmpty { listOf(RichTextBlock()) }
        )
    }
}

enum class RichTextBlockType { PARAGRAPH, SUBHEADING, TITLE, ORDERED_LIST, UNORDERED_LIST }
enum class RichTextAlignment { START, CENTER, END }

data class RichTextBlock(
    val text: String = "",
    val type: RichTextBlockType = RichTextBlockType.PARAGRAPH,
    val alignment: RichTextAlignment = RichTextAlignment.START,
    val spans: List<RichTextSpan> = emptyList()
) {
    fun normalized(): RichTextBlock {
        val safeText = text.take(RichTextDocument.MAX_BLOCK_LENGTH)
        return copy(spans = spans.mapNotNull { it.normalizedFor(safeText) })
    }
}

data class RichTextSpan(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val color: String? = null,
    val link: String? = null
) {
    fun normalizedFor(text: String): RichTextSpan? {
        val safeStart = start.coerceIn(0, text.length)
        val safeEnd = end.coerceIn(0, text.length)
        if (safeStart >= safeEnd) return null
        val safeColor = color?.takeIf(RichTextValidator::isSafeColor)
        val safeLink = link?.takeIf(RichTextValidator::isSafeLink)
        return copy(start = safeStart, end = safeEnd, color = safeColor, link = safeLink)
            .takeIf { it.bold || it.italic || it.underline || it.color != null || it.link != null }
    }
}

object RichTextValidator {
    private val colorPattern = Regex("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")
    fun isSafeColor(value: String): Boolean = colorPattern.matches(value)
    fun isSafeLink(value: String): Boolean {
        val lower = value.trim().lowercase()
        return (lower.startsWith("https://") || lower.startsWith("http://")) && !value.any { it.isWhitespace() }
    }
}

/** Small JSON codec to keep persistence dependency-free and usable in local JVM tests. */
object RichTextJsonCodec {
    fun encode(document: RichTextDocument): String {
        val safe = document.normalized()
        return buildString {
            append("{\"version\":").append(safe.version).append(",\"blocks\":[")
            safe.blocks.forEachIndexed { index, block ->
                if (index > 0) append(',')
                append("{\"text\":").append(string(block.text))
                append(",\"type\":").append(string(block.type.name))
                append(",\"alignment\":").append(string(block.alignment.name)).append(",\"spans\":[")
                block.spans.forEachIndexed { spanIndex, span ->
                    if (spanIndex > 0) append(',')
                    append("{\"start\":").append(span.start).append(",\"end\":").append(span.end)
                    append(",\"bold\":").append(span.bold).append(",\"italic\":").append(span.italic)
                    append(",\"underline\":").append(span.underline)
                    span.color?.let { append(",\"color\":").append(string(it)) }
                    span.link?.let { append(",\"link\":").append(string(it)) }
                    append('}')
                }
                append("]}")
            }
            append("]}")
        }
    }

    fun decodeOrNull(json: String?): RichTextDocument? = runCatching {
        if (json.isNullOrBlank()) return null
        val root = JsonReader(json).value() as? Map<*, *> ?: return null
        val version = (root["version"] as? Number)?.toInt() ?: return null
        if (version != RichTextDocument.CURRENT_VERSION) return null
        val blocks = (root["blocks"] as? List<*>)?.mapNotNull(::blockFromMap) ?: return null
        RichTextDocument(version, blocks).normalized()
    }.getOrNull()

    fun decodeOrPlainText(json: String?, plainText: String): RichTextDocument =
        decodeOrNull(json) ?: RichTextDocument.fromPlainText(plainText)

    private fun blockFromMap(value: Any?): RichTextBlock? {
        val map = value as? Map<*, *> ?: return null
        val text = map["text"] as? String ?: return null
        val type = enumValueOrDefault<RichTextBlockType>(map["type"] as? String, RichTextBlockType.PARAGRAPH)
        val alignment = enumValueOrDefault<RichTextAlignment>(map["alignment"] as? String, RichTextAlignment.START)
        val spans = (map["spans"] as? List<*>)?.mapNotNull(::spanFromMap).orEmpty()
        return RichTextBlock(text, type, alignment, spans).normalized()
    }

    private fun spanFromMap(value: Any?): RichTextSpan? {
        val map = value as? Map<*, *> ?: return null
        val start = (map["start"] as? Number)?.toInt() ?: return null
        val end = (map["end"] as? Number)?.toInt() ?: return null
        return RichTextSpan(start, end, map["bold"] == true, map["italic"] == true, map["underline"] == true,
            map["color"] as? String, map["link"] as? String)
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String?, default: T): T =
        value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default

    private fun string(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
        .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\""

    private class JsonReader(private val source: String) {
        private var index = 0
        fun value(): Any? = readValue().also { whitespace(); require(index == source.length) }
        private fun readValue(): Any? { whitespace(); return when (source.getOrNull(index)) {
            '{' -> obj(); '[' -> array(); '"' -> text(); 't' -> literal("true", true); 'f' -> literal("false", false)
            'n' -> literal("null", null); else -> number()
        } }
        private fun obj(): Map<String, Any?> { take('{'); val result = linkedMapOf<String, Any?>(); whitespace(); if (takeIf('}')) return result
            do { val key = text(); whitespace(); take(':'); result[key] = readValue(); whitespace() } while (takeIf(',')); take('}'); return result }
        private fun array(): List<Any?> { take('['); val result = mutableListOf<Any?>(); whitespace(); if (takeIf(']')) return result
            do { result += readValue(); whitespace() } while (takeIf(',')); take(']'); return result }
        private fun text(): String { take('"'); return buildString { while (true) { val char = source[index++]; if (char == '"') return@buildString
            if (char != '\\') append(char) else when (val escaped = source[index++]) { '"', '\\', '/' -> append(escaped); 'b' -> append('\b'); 'f' -> append('\u000C'); 'n' -> append('\n'); 'r' -> append('\r'); 't' -> append('\t'); 'u' -> append(source.substring(index, index + 4).toInt(16).toChar()).also { index += 4 }; else -> error("Invalid escape") } } } }
        private fun number(): Number { val start = index; while (source.getOrNull(index)?.let { it.isDigit() || it in ".-+eE" } == true) index++; return source.substring(start, index).toDouble() }
        private fun literal(word: String, result: Any?): Any? { require(source.startsWith(word, index)); index += word.length; return result }
        private fun whitespace() { while (source.getOrNull(index)?.isWhitespace() == true) index++ }
        private fun take(char: Char) { whitespace(); require(source.getOrNull(index++) == char) }
        private fun takeIf(char: Char): Boolean { whitespace(); return if (source.getOrNull(index) == char) { index++; true } else false }
    }
}
