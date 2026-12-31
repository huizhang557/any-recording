package com.example.any_recording.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/** Strict reader for a single-note Markdown ZIP. */
class MarkdownZipImporter {
    fun read(input: InputStream): MarkdownZipImportPreview {
        val entries = linkedMapOf<String, ByteArray>()
        var count = 0
        var totalImages = 0L
        try {
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    count++
                    if (count > MAX_ENTRIES) fail("ZIP 条目过多")
                    val name = entry.name
                    validateEntry(entry, name)
                    if (entries.containsKey(name)) fail("ZIP 包含重复文件：$name")
                    val bytes = readLimited(zip, if (name == NOTE_ENTRY) MAX_MARKDOWN_BYTES else MAX_IMAGE_BYTES)
                    if (name != NOTE_ENTRY) {
                        totalImages += bytes.size
                        if (totalImages > MAX_TOTAL_IMAGE_BYTES) fail("图片总大小不能超过 50MB")
                    }
                    entries[name] = bytes
                    zip.closeEntry()
                }
            }
        } catch (error: MarkdownZipImportException) { throw error }
        catch (error: Exception) { throw MarkdownZipImportException("Markdown ZIP 无法读取或已损坏", error) }
        val markdown = entries[NOTE_ENTRY]?.toString(Charsets.UTF_8) ?: fail("Markdown ZIP 缺少 note.md")
        val imageEntries = entries.filterKeys { it.startsWith("images/") }.toSortedMap(compareBy { imageNumber(it) })
        if (imageEntries.size > MAX_IMAGE_COUNT) fail("图片数量不能超过 $MAX_IMAGE_COUNT 张")
        val preview = parseMarkdown(markdown)
        val references = IMAGE_REFERENCE.findAll(markdown).map { unescape(it.groupValues[1]) }.toList()
        if (references.any { it !in imageEntries.keys }) fail("Markdown 引用了不存在的图片")
        if (imageEntries.keys.any { it !in references }) fail("存在未被 note.md 引用的图片")
        return preview.copy(images = imageEntries.map { (name, bytes) -> MarkdownZipImage(name, bytes) })
    }

    fun read(bytes: ByteArray): MarkdownZipImportPreview = read(ByteArrayInputStream(bytes))

    private fun validateEntry(entry: ZipEntry, name: String) {
        if (entry.isDirectory || name.startsWith("/") || name.startsWith("\\") || name.contains("\\") || name.split('/').any { it == ".." || it.isEmpty() }) fail("ZIP 包含非法路径：$name")
        if (name != NOTE_ENTRY && !IMAGE_ENTRY.matches(name)) fail("ZIP 包含未知文件：$name")
    }

    private fun readLimited(input: InputStream, limit: Long): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > limit) fail(if (limit == MAX_IMAGE_BYTES) "图片过大，单张不能超过 10MB" else "note.md 过大")
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun parseMarkdown(markdown: String): MarkdownZipImportPreview {
        val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').lines()
        val titleIndex = lines.indexOfFirst { it.trimStart().startsWith("# ") }
        val title = titleIndex.takeIf { it >= 0 }?.let { unescape(lines[it].trimStart().removePrefix("# ").trim()) }.orEmpty()
        val body = lines.drop(if (titleIndex >= 0) titleIndex + 1 else 0)
            .filterNot { it.matches(Regex("^- (文件夹|类型|待办|提醒)：.*")) || it == "## 自定义字段" }
            .joinToString("\n") { unescapeMarkdown(it) }.replace(Regex("(?m)^\\s*$"), "").trim()
        if (title.isBlank() && body.isBlank()) fail("note.md 不包含可导入的标题或正文")
        val document = RichTextInterchangeCodec.fromMarkdown(body)
            .copy(blocks = RichTextInterchangeCodec.fromMarkdown(body).blocks.filterNot { it.type == RichTextBlockType.IMAGE }).normalized()
        return MarkdownZipImportPreview(title, document.plainText(), RichTextJsonCodec.encode(document), document.plainText().take(PREVIEW_SUMMARY_LENGTH))
    }

    companion object {
        const val NOTE_ENTRY = "note.md"
        const val MAX_IMAGE_COUNT = 9
        const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L
        const val MAX_TOTAL_IMAGE_BYTES = 50L * 1024L * 1024L
        const val MAX_MARKDOWN_BYTES = 1L * 1024L * 1024L
        const val MAX_ENTRIES = 11
        const val PREVIEW_SUMMARY_LENGTH = 500
        private val IMAGE_ENTRY = Regex("images/image-[1-9]\\.[A-Za-z0-9]{1,8}")
        private val IMAGE_REFERENCE = Regex("!\\[[^]]*]\\((images/image-[1-9]\\.[A-Za-z0-9]{1,8})\\)")
        private fun imageNumber(name: String): Int = Regex("image-(\\d+)").find(name)?.groupValues?.get(1)?.toIntOrNull() ?: Int.MAX_VALUE
        private fun unescapeMarkdown(value: String): String = unescape(value).replace(Regex("!\\[([^]]*)]\\([^)]*\\)"), "")
        private fun unescape(value: String): String = value.replace(Regex("\\\\([\\\\`*_{}\\[\\]()#+.!|<>~-])"), "$1")
        private fun fail(message: String): Nothing = throw MarkdownZipImportException(message)
    }
}

data class MarkdownZipImage(val entryName: String, val bytes: ByteArray) { val sizeBytes: Long get() = bytes.size.toLong() }
data class MarkdownZipImportPreview(val title: String, val note: String, val richTextJson: String, val summary: String, val images: List<MarkdownZipImage> = emptyList()) { val totalImageBytes: Long get() = images.sumOf { it.sizeBytes } }
class MarkdownZipImportException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)
private fun fail(message: String): Nothing = throw MarkdownZipImportException(message)
