package com.example.any_recording.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID

/** Owns private copies of picked images without exposing filesystem paths. */
class ImagePersistenceManager(context: Context) {
    private val appContext = context.applicationContext
    private val resolver: ContentResolver = appContext.contentResolver
    private val imageDirectory = File(appContext.filesDir, IMAGE_DIRECTORY).apply { mkdirs() }

    fun copyFrom(uri: Uri): String {
        val source = uri.toString()
        if (!source.startsWith("content://", true) && !source.startsWith("file://", true)) {
            throw ImagePersistenceException("不支持的图片来源")
        }
        val input = openInput(uri) ?: throw ImagePersistenceException("无法读取图片")
        return input.use { sourceStream -> copyInput(sourceStream, extensionFor(uri), imageDirectory) }
    }

    private fun copyInput(input: InputStream, extension: String, directory: File): String {
        val id = UUID.randomUUID().toString()
        var temporaryFile: File? = null
        var finalFile: File? = null
        try {
            val safeDirectory = directory.canonicalFile
            if (!safeDirectory.exists() && !safeDirectory.mkdirs()) {
                throw ImagePersistenceException("无法创建图片目录")
            }
            finalFile = safeFile(id + extension, safeDirectory)
            // The temporary name must obey the same filename policy as the final file.
            temporaryFile = safeFile("$id.tmp", safeDirectory)
            temporaryFile.outputStream().use { target ->
                copyWithLimit(input, target, MAX_IMAGE_BYTES)
                target.fd.sync()
            }
            try {
                java.nio.file.Files.move(
                    temporaryFile.toPath(),
                    finalFile.toPath(),
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE
                )
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                java.nio.file.Files.move(temporaryFile.toPath(), finalFile.toPath())
            }
            return toAppUri(id + extension)
        } catch (exception: Exception) {
            temporaryFile?.delete()
            finalFile?.delete()
            if (exception is ImagePersistenceException) throw exception
            throw ImagePersistenceException("图片复制失败，请重试", exception)
        }
    }

    /** Copies a trusted backup entry into private storage using the same bounded atomic writer. */
    fun copyPrivateImage(input: InputStream, extension: String = ".img"): String {
        val safeExtension = extension.trim().takeIf { it.matches(Regex("\\.[A-Za-z0-9]{1,8}")) } ?: ".img"
        return input.use { copyInput(it, safeExtension, imageDirectory) }
    }


    fun openInputStream(uriString: String): InputStream? {
        val fileName = parseOwnedFileName(uriString) ?: return null
        return safeFile(fileName).takeIf(File::isFile)?.inputStream()
    }

    fun exists(uriString: String): Boolean = parseOwnedFileName(uriString)?.let { safeFile(it).isFile } == true

    fun delete(uriString: String): Boolean = parseOwnedFileName(uriString)?.let { safeFile(it).delete() } == true

    fun cleanupUnreferencedImages(referencedUris: Set<String>) {
        val referencedFiles = referencedUris.mapNotNull(::parseOwnedFileName).toSet()
        imageDirectory.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in referencedFiles) file.delete()
        }
    }

    private fun openInput(uri: Uri): InputStream? = if (uri.scheme.equals("file", true)) {
        uri.path?.let(::File)?.takeIf(File::isFile)?.inputStream()
    } else resolver.openInputStream(uri)

    private fun extensionFor(uri: Uri): String {
        val mime = resolver.getType(uri).orEmpty().lowercase()
        val extension = MIME_EXTENSIONS[mime] ?: uri.path.orEmpty().substringAfterLast('.', "").takeIf { it.length in 1..8 && it.all(Char::isLetterOrDigit) }
        return extension?.let { ".${it.lowercase()}" } ?: ".img"
    }

    private fun safeFile(fileName: String): File = safeFile(fileName, imageDirectory)

    private fun safeFile(fileName: String, directory: File): File {
        require(SAFE_FILE_NAME.matches(fileName)) { "非法图片文件名" }
        val safeDirectory = directory.canonicalFile
        val file = File(safeDirectory, fileName)
        require(file.parentFile?.canonicalFile == safeDirectory) { "非法图片路径" }
        return file
    }

    private fun parseOwnedFileName(uriString: String): String? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (!uri.scheme.equals(APP_SCHEME, true) || uri.authority != APP_AUTHORITY) return null
        val fileName = uri.pathSegments.singleOrNull() ?: return null
        return fileName.takeIf { SAFE_FILE_NAME.matches(it) }
    }

    private fun toAppUri(fileName: String): String = "$APP_SCHEME://$APP_AUTHORITY/$fileName"

    companion object {
        const val APP_SCHEME = "app-image"
        private const val APP_AUTHORITY = "private"
        const val IMAGE_DIRECTORY = "record_images"
        const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L
        private val SAFE_FILE_NAME = Regex("[0-9a-fA-F-]{36}(\\.[A-Za-z0-9]{1,8})?")
        private val MIME_EXTENSIONS = mapOf("image/jpeg" to "jpg", "image/png" to "png", "image/webp" to "webp", "image/gif" to "gif", "image/heic" to "heic", "image/heif" to "heif")

        private val OWNED_URI = Regex("app-image://private/[0-9a-fA-F-]{36}(\\.[A-Za-z0-9]{1,8})?")
        fun isOwnedUri(value: String): Boolean = OWNED_URI.matches(value.trim())

        private fun copyWithLimit(input: InputStream, output: java.io.OutputStream, limit: Long) {
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > limit) throw ImagePersistenceException("图片过大，单张图片不能超过 10MB")
                output.write(buffer, 0, count)
            }
        }

        internal fun copyInputForTest(input: InputStream, extension: String, directory: File): String {
            val id = UUID.randomUUID().toString()
            var temporaryFile: File? = null
            var finalFile: File? = null
            try {
                val safeDirectory = directory.canonicalFile
                if (!safeDirectory.exists() && !safeDirectory.mkdirs()) {
                    throw ImagePersistenceException("无法创建图片目录")
                }
                finalFile = safeFileForTest(id + extension, safeDirectory)
                temporaryFile = safeFileForTest("$id.tmp", safeDirectory)
                temporaryFile.outputStream().use { target ->
                    copyWithLimit(input, target, MAX_IMAGE_BYTES)
                    target.fd.sync()
                }
                try {
                    java.nio.file.Files.move(temporaryFile.toPath(), finalFile.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE)
                } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                    java.nio.file.Files.move(temporaryFile.toPath(), finalFile.toPath())
                }
                return "${APP_SCHEME}://private/$id$extension"
            } catch (exception: Exception) {
                temporaryFile?.delete()
                finalFile?.delete()
                if (exception is ImagePersistenceException) throw exception
                throw ImagePersistenceException("图片复制失败，请重试", exception)
            }
        }

        internal fun openInputStreamForTest(uriString: String, directory: File): InputStream? {
            if (!OWNED_URI.matches(uriString.trim())) return null
            val fileName = uriString.substringAfterLast('/')
            return safeFileForTest(fileName, directory).takeIf(File::isFile)?.inputStream()
        }

        private fun safeFileForTest(fileName: String, directory: File): File {
            require(SAFE_FILE_NAME.matches(fileName)) { "非法图片文件名" }
            val file = File(directory.canonicalFile, fileName)
            require(file.parentFile?.canonicalFile == directory.canonicalFile) { "非法图片路径" }
            return file
        }
    }
}

class ImagePersistenceException(message: String, cause: Throwable? = null) : IOException(message, cause)
