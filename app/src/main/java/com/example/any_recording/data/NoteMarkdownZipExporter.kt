package com.example.any_recording.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Creates a short-lived ZIP containing note.md and only safely named image entries. */
class NoteMarkdownZipExporter(context: Context) {
    private val appContext = context.applicationContext
    private val resolver: ContentResolver = appContext.contentResolver
    private val imageStorage = ImagePersistenceManager(appContext)

    fun export(
        record: Record,
        fields: List<RecordField>,
        imageUris: List<String>,
        folderName: String? = null,
        exportDirectory: File = File(appContext.cacheDir, EXPORT_DIRECTORY),
    ): File {
        val uris = imageUris.map(String::trim).filter(String::isNotBlank).distinct()
        require(uris.size <= MAX_IMAGE_COUNT) { "图片数量不能超过 $MAX_IMAGE_COUNT 张" }
        val directory = exportDirectory.canonicalFile
        require(directory.path.startsWith(appContext.cacheDir.canonicalFile.path + File.separator)) { "非法导出目录" }
        if (!directory.exists() && !directory.mkdirs()) error("无法创建导出目录")
        val output = File(directory, "note-${System.currentTimeMillis()}.zip").canonicalFile
        val temporary = File(directory, output.name + ".tmp").canonicalFile
        require(temporary.parentFile == directory && output.parentFile == directory) { "非法导出文件路径" }
        var completed = false
        try {
            ZipOutputStream(temporary.outputStream().buffered()).use { zip ->
                val references = mutableListOf<String?>()
                var totalBytes = 0L
                uris.forEachIndexed { index, uriString ->
                    val input = openInput(uriString)
                    if (input == null) {
                        references += null
                    } else {
                        val extension = extensionFor(uriString).also { require(SAFE_EXTENSION.matches(it)) { "非法图片扩展名" } }
                        val entryName = "images/image-${index + 1}$extension"
                        zip.putNextEntry(ZipEntry(entryName))
                        val bytes = copyLimited(input, zip, MAX_IMAGE_BYTES, MAX_TOTAL_IMAGE_BYTES - totalBytes)
                        input.close()
                        zip.closeEntry()
                        totalBytes += bytes
                        references += entryName
                    }
                }
                val markdown = NoteMarkdownCodec.encode(record, fields, uris, folderName, references)
                zip.putNextEntry(ZipEntry(NOTE_ENTRY))
                zip.write(markdown.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            Files.move(temporary.toPath(), output.toPath(), StandardCopyOption.ATOMIC_MOVE)
            completed = true
            return output
        } catch (exception: Exception) {
            throw if (exception is NoteMarkdownZipException) exception else NoteMarkdownZipException(exception.message ?: "Markdown ZIP 导出失败", exception)
        } finally {
            if (!completed) temporary.delete()
        }
    }

    private fun openInput(uriString: String): InputStream? {
        imageStorage.openInputStream(uriString)?.let { return it }
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        return when {
            uri.scheme.equals("file", true) -> uri.path?.let(::File)?.takeIf(File::isFile)?.inputStream()
            uri.scheme.equals("content", true) -> resolver.openInputStream(uri)
            else -> null
        }
    }

    private fun copyLimited(input: InputStream, output: ZipOutputStream, perImageLimit: Long, remainingTotal: Long): Long {
        val limit = minOf(perImageLimit, remainingTotal)
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > limit) throw NoteMarkdownZipException("图片过大，Markdown ZIP 图片总大小不能超过 50MB，单张不能超过 10MB")
            output.write(buffer, 0, count)
        }
        return total
    }

    private fun extensionFor(uriString: String): String {
        val uri = Uri.parse(uriString)
        val mime = if (uri.scheme.equals("content", true)) resolver.getType(uri).orEmpty().lowercase() else ""
        val extension = mapOf("image/jpeg" to "jpg", "image/png" to "png", "image/webp" to "webp", "image/gif" to "gif", "image/heic" to "heic", "image/heif" to "heif")[mime]
            ?: uri.path.orEmpty().substringAfterLast('.', "img").takeIf { it.length in 1..8 && it.all(Char::isLetterOrDigit) }
            ?: "img"
        return ".$extension".lowercase()
    }

    companion object {
        const val NOTE_ENTRY = "note.md"
        const val EXPORT_DIRECTORY = "markdown-export"
        const val MAX_IMAGE_COUNT = 9
        const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L
        const val MAX_TOTAL_IMAGE_BYTES = 50L * 1024L * 1024L
        private val SAFE_EXTENSION = Regex("\\.[a-z0-9]{1,8}")
    }
}

class NoteMarkdownZipException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)
