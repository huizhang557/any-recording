package com.example.any_recording.data

/** Versioned, deliberately limited rich-text format used for note bodies. */
data class RichTextDocument(
    val version: Int = CURRENT_VERSION,
    val blocks: List<RichTextBlock> = listOf(RichTextBlock())
) {
    fun plainText(): String = blocks.filterNot { it.type == RichTextBlockType.IMAGE }.joinToString("\n") { it.text }

    /** Keeps persisted input bounded and removes unsafe or invalid formatting. */
    fun normalized(): RichTextDocument = copy(
        version = CURRENT_VERSION,
        blocks = blocks.take(MAX_BLOCKS).mapNotNull { it.normalizedOrNull() }.ifEmpty { listOf(RichTextBlock()) }
    )

    /**
     * Compatibility helper for the retired single-line editor.
     *
     * Image blocks are intentionally omitted. Newer visual block types are reduced to one
     * paragraph so a v1.5-style edit can always be saved as a single editable text block.
     */
    fun asSingleEditableBlock(): RichTextDocument {
        val safe = normalized()
        val textBlocks = safe.blocks.filterNot { it.type == RichTextBlockType.IMAGE }
        if (textBlocks.size == 1) {
            val block = textBlocks.single()
            return RichTextDocument(
                blocks = listOf(
                    block.copy(
                        type = block.type.takeIf {
                            it in setOf(
                                RichTextBlockType.PARAGRAPH,
                                RichTextBlockType.SUBHEADING,
                                RichTextBlockType.TITLE,
                                RichTextBlockType.ORDERED_LIST,
                                RichTextBlockType.UNORDERED_LIST,
                            )
                        } ?: RichTextBlockType.PARAGRAPH,
                    ),
                ),
            )
        }
        return RichTextDocument(blocks = listOf(RichTextBlock(safe.plainText().take(MAX_BLOCK_LENGTH))))
    }

    companion object {
        // Kept at v1: the optional imageUri field and enum value are backward compatible with v1 objects.
        const val CURRENT_VERSION = 1
        const val MAX_BLOCKS = 100
        const val MAX_BLOCK_LENGTH = 10_000
        const val MAX_IMAGES = 9
        fun fromPlainText(text: String): RichTextDocument = RichTextDocument(
            blocks = text.split('\n').take(MAX_BLOCKS).map { RichTextBlock(text = it.take(MAX_BLOCK_LENGTH)) }
                .ifEmpty { listOf(RichTextBlock()) }
        )
    }
}

enum class RichTextBlockType { PARAGRAPH, SUBHEADING, TITLE, ORDERED_LIST, UNORDERED_LIST, QUOTE, CODE, TABLE, IMAGE }
enum class RichTextAlignment { START, CENTER, END }

data class RichTextBlock(
    val text: String = "",
    val type: RichTextBlockType = RichTextBlockType.PARAGRAPH,
    val alignment: RichTextAlignment = RichTextAlignment.START,
    val spans: List<RichTextSpan> = emptyList(),
    val imageUri: String? = null
) {
    fun normalizedOrNull(): RichTextBlock? = if (type == RichTextBlockType.IMAGE) {
        imageUri?.trim()?.takeIf(RichTextValidator::isSafeImageUri)?.let { RichTextBlock(type = RichTextBlockType.IMAGE, imageUri = it) }
    } else {
        val safeText = text.take(RichTextDocument.MAX_BLOCK_LENGTH)
        copy(imageUri = null, spans = spans.mapNotNull { it.normalizedFor(safeText) }.sortedWith(compareBy(RichTextSpan::start, RichTextSpan::end)))
    }
    fun normalized(): RichTextBlock = normalizedOrNull() ?: RichTextBlock()
}

data class RichTextSpan(
    val start: Int, val end: Int, val bold: Boolean = false, val italic: Boolean = false,
    val underline: Boolean = false, val color: String? = null, val link: String? = null
) {
    fun normalizedFor(text: String): RichTextSpan? {
        val safeStart = start.coerceIn(0, text.length); val safeEnd = end.coerceIn(0, text.length)
        if (safeStart >= safeEnd) return null
        return copy(start = safeStart, end = safeEnd, color = color?.takeIf(RichTextValidator::isSafeColor), link = link?.takeIf(RichTextValidator::isSafeLink))
            .takeIf { it.bold || it.italic || it.underline || it.color != null || it.link != null }
    }
}

object RichTextValidator {
    private val colorPattern = Regex("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")
    fun isSafeColor(value: String): Boolean = colorPattern.matches(value)
    fun isSafeLink(value: String): Boolean { val trimmed = value.trim(); return (trimmed.startsWith("https://", true) || trimmed.startsWith("http://", true)) && trimmed.none(Char::isWhitespace) }
    /** Picker URIs remain supported for legacy records; app-image is the private persisted format. */
    fun isSafeImageUri(value: String): Boolean = value.trim().let {
        it.startsWith("content://", true) || it.startsWith("file://", true) || ImagePersistenceManager.isOwnedUri(it)
    }
}

/** Shared image-block operations keep record_images as the image index while the document owns flow order. */
object RichTextImages {
    fun blockUris(document: RichTextDocument): List<String> = document.normalized().blocks.mapNotNull { it.imageUri }.distinct().take(RichTextDocument.MAX_IMAGES)
    fun merge(document: RichTextDocument, attachmentUris: List<String>): List<String> =
        (blockUris(document) + attachmentUris.map(String::trim).filter(RichTextValidator::isSafeImageUri)).distinct().take(RichTextDocument.MAX_IMAGES)
    fun appendLegacyAttachments(document: RichTextDocument, attachmentUris: List<String>): RichTextDocument {
        val safe = document.normalized(); val additions = attachmentUris.map(String::trim).filter(RichTextValidator::isSafeImageUri).filter { it !in blockUris(safe) }
        return safe.copy(blocks = (safe.blocks + additions.take((RichTextDocument.MAX_IMAGES - blockUris(safe).size).coerceAtLeast(0)).map { RichTextBlock(type = RichTextBlockType.IMAGE, imageUri = it) }).take(RichTextDocument.MAX_BLOCKS)).normalized()
    }
    fun insertAfter(document: RichTextDocument, blockIndex: Int, imageUris: List<String>): RichTextDocument {
        val safe = document.normalized(); val existing = blockUris(safe)
        val additions = imageUris.map(String::trim).filter(RichTextValidator::isSafeImageUri).filter { it !in existing }
            .take((RichTextDocument.MAX_IMAGES - existing.size).coerceAtLeast(0))
        if (additions.isEmpty()) return safe
        val blocks = safe.blocks.toMutableList(); blocks.addAll((blockIndex + 1).coerceIn(0, blocks.size), additions.map { RichTextBlock(type = RichTextBlockType.IMAGE, imageUri = it) })
        return safe.copy(blocks = blocks.take(RichTextDocument.MAX_BLOCKS)).normalized()
    }
    /** Backup imageUris are authoritative: repair flow blocks by order and remove stale embedded URIs. */
    fun reconcileWithAttachments(document: RichTextDocument, attachmentUris: List<String>): RichTextDocument {
        val authoritative = attachmentUris.map(String::trim).filter(RichTextValidator::isSafeImageUri).distinct().take(RichTextDocument.MAX_IMAGES)
        val iterator = authoritative.iterator(); val repaired = document.normalized().blocks.mapNotNull { block ->
            if (block.type != RichTextBlockType.IMAGE) block else if (iterator.hasNext()) RichTextBlock(type = RichTextBlockType.IMAGE, imageUri = iterator.next()) else null
        }.toMutableList()
        while (iterator.hasNext() && repaired.size < RichTextDocument.MAX_BLOCKS) repaired += RichTextBlock(type = RichTextBlockType.IMAGE, imageUri = iterator.next())
        return RichTextDocument(blocks = repaired).normalized()
    }
    fun withoutImages(document: RichTextDocument): RichTextDocument = document.normalized().copy(blocks = document.normalized().blocks.filterNot { it.type == RichTextBlockType.IMAGE }.ifEmpty { listOf(RichTextBlock()) })
}

/** Small JSON codec; it intentionally has no HTML dependency and accepts legacy v1 documents. */
object RichTextJsonCodec {
    fun encode(document: RichTextDocument): String {
        val safe = document.normalized()
        return buildString { append("{\"version\":").append(safe.version).append(",\"blocks\":["); safe.blocks.forEachIndexed { index, block ->
            if (index > 0) append(','); append("{\"text\":").append(string(block.text)).append(",\"type\":").append(string(block.type.name)).append(",\"alignment\":").append(string(block.alignment.name))
            block.imageUri?.let { append(",\"imageUri\":").append(string(it)) }; append(",\"spans\":["); block.spans.forEachIndexed { spanIndex, span ->
                if (spanIndex > 0) append(','); append("{\"start\":").append(span.start).append(",\"end\":").append(span.end).append(",\"bold\":").append(span.bold).append(",\"italic\":").append(span.italic).append(",\"underline\":").append(span.underline)
                span.color?.let { append(",\"color\":").append(string(it)) }; span.link?.let { append(",\"link\":").append(string(it)) }; append('}')
            }; append("]}") }; append("]}")
        }
    }
    fun decodeOrNull(json: String?): RichTextDocument? = runCatching {
        if (json.isNullOrBlank()) return null; val root = JsonReader(json).value() as? Map<*, *> ?: return null
        val version = (root["version"] as? Number)?.toInt() ?: return null; if (version != RichTextDocument.CURRENT_VERSION) return null
        RichTextDocument(version, (root["blocks"] as? List<*>)?.mapNotNull(::blockFromMap) ?: return null).normalized()
    }.getOrNull()
    fun decodeOrPlainText(json: String?, plainText: String): RichTextDocument = decodeOrNull(json) ?: RichTextDocument.fromPlainText(plainText)
    private fun blockFromMap(value: Any?): RichTextBlock? { val map = value as? Map<*, *> ?: return null; val type = enumValueOrDefault(map["type"] as? String, RichTextBlockType.PARAGRAPH); val text = map["text"] as? String ?: ""; return RichTextBlock(text, type, enumValueOrDefault(map["alignment"] as? String, RichTextAlignment.START), (map["spans"] as? List<*>)?.mapNotNull(::spanFromMap).orEmpty(), map["imageUri"] as? String).normalizedOrNull() }
    private fun spanFromMap(value: Any?): RichTextSpan? { val map = value as? Map<*, *> ?: return null; val start = (map["start"] as? Number)?.toInt() ?: return null; val end = (map["end"] as? Number)?.toInt() ?: return null; return RichTextSpan(start, end, map["bold"] == true, map["italic"] == true, map["underline"] == true, map["color"] as? String, map["link"] as? String) }
    private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String?, default: T): T = value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default
    private fun string(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\""
    private class JsonReader(private val source: String) { private var index = 0; fun value(): Any? = readValue().also { whitespace(); require(index == source.length) }; private fun readValue(): Any? { whitespace(); return when (source.getOrNull(index)) { '{' -> obj(); '[' -> array(); '"' -> text(); 't' -> literal("true", true); 'f' -> literal("false", false); 'n' -> literal("null", null); else -> number() } }; private fun obj(): Map<String, Any?> { take('{'); val result = linkedMapOf<String, Any?>(); whitespace(); if (takeIf('}')) return result; do { val key = text(); take(':'); result[key] = readValue(); whitespace() } while (takeIf(',')); take('}'); return result }; private fun array(): List<Any?> { take('['); val result = mutableListOf<Any?>(); whitespace(); if (takeIf(']')) return result; do { result += readValue(); whitespace() } while (takeIf(',')); take(']'); return result }; private fun text(): String { take('"'); return buildString { while (true) { val char = source[index++]; if (char == '"') return@buildString; if (char != '\\') append(char) else when (val escaped = source[index++]) { '"', '\\', '/' -> append(escaped); 'b' -> append('\b'); 'f' -> append('\u000C'); 'n' -> append('\n'); 'r' -> append('\r'); 't' -> append('\t'); 'u' -> append(source.substring(index, index + 4).toInt(16).toChar()).also { index += 4 }; else -> error("Invalid escape") } } } }; private fun number(): Number { val start = index; while (source.getOrNull(index)?.let { it.isDigit() || it in ".-+eE" } == true) index++; return source.substring(start, index).toDouble() }; private fun literal(word: String, result: Any?): Any? { require(source.startsWith(word, index)); index += word.length; return result }; private fun whitespace() { while (source.getOrNull(index)?.isWhitespace() == true) index++ }; private fun take(char: Char) { whitespace(); require(source.getOrNull(index++) == char) }; private fun takeIf(char: Char): Boolean { whitespace(); return if (source.getOrNull(index) == char) { index++; true } else false } }
}
