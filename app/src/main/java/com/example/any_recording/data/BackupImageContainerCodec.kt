package com.example.any_recording.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Versioned image-inclusive backup container. The encrypted envelope remains unchanged. */
object BackupImageContainerCodec {
    private const val MAGIC = "ANYREC-IMAGES-1"
    private const val VERSION = 1
    private const val MANIFEST = "manifest.json"
    private const val BACKUP = "backup.json"
    private const val MAX_TOTAL_BYTES = 100L * 1024L * 1024L
    private const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L
    private const val MAX_ENTRIES = 512
    private val imageName = Regex("images/image-[0-9]+\\.[A-Za-z0-9]{1,8}")
    private val legacyImageName = Regex("images/record-[0-9]+-image-[0-9]+\\.[A-Za-z0-9]{1,8}")

    data class RestorePlan(
        val snapshot: BackupSnapshot,
        val imageEntries: Map<String, ByteArray>,
        /** Original image URI (or entry name for legacy containers) to ZIP entry name. */
        val imageReferences: Map<String, String>,
        val imageCount: Int = imageEntries.size,
        val imageBytes: Long = imageEntries.values.sumOf { it.size.toLong() }
    ) {
        val containsImages: Boolean get() = imageEntries.isNotEmpty()
    }

    data class BackupPreview(val snapshot: BackupSnapshot, val restorePlan: RestorePlan? = null)


    fun encode(snapshot: BackupSnapshot, imageStorage: ImagePersistenceManager): ByteArray {
        val images = linkedMapOf<String, ByteArray>()
        val references = linkedMapOf<String, String>()
        snapshot.records.flatMap { it.imageUris }.distinct().forEachIndexed { index, uri ->
            val input = imageStorage.openInputStream(uri)
                ?: throw IllegalArgumentException("备份图片缺失，无法导出")
            val bytes = input.use { readLimited(it, MAX_IMAGE_BYTES, "图片过大，单张图片不能超过 10MB") }
            val entry = "images/image-$index.img"
            images[entry] = bytes
            references[uri] = entry
        }
        require(images.size <= MAX_ENTRIES) { "备份图片数量过多" }
        val manifestJson = JSONObject().apply {
            put("magic", MAGIC)
            put("version", VERSION)
            put("backupEntry", BACKUP)
            put("images", JSONArray(references.map { (uri, entry) -> JSONObject().put("uri", uri).put("entry", entry) }))
        }.toString()
        return ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry(MANIFEST)); zip.write(manifestJson.toByteArray()); zip.closeEntry()
                zip.putNextEntry(ZipEntry(BACKUP)); zip.write(BackupJsonCodec.encode(snapshot)); zip.closeEntry()
                images.forEach { (entry, bytes) -> zip.putNextEntry(ZipEntry(entry)); zip.write(bytes); zip.closeEntry() }
            }
        }.toByteArray()
    }

    fun writeEncrypted(output: OutputStream, snapshot: BackupSnapshot, imageStorage: ImagePersistenceManager, password: CharArray) {
        EncryptedBackupCodec.write(output, encode(snapshot, imageStorage), password)
    }

    /** Reads a decrypted container and rejects unsafe or resource-exhausting ZIPs. */
    fun read(bytes: ByteArray): RestorePlan {
        require(bytes.size <= MAX_TOTAL_BYTES + 4L * 1024L * 1024L) { "图片备份文件过大" }
        val entries = linkedMapOf<String, ByteArray>()
        var total = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var count = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                count++
                require(count <= MAX_ENTRIES) { "备份条目数量过多" }
                val name = entry.name ?: throw IllegalArgumentException("备份包含非法路径")
                require(!entry.isDirectory && isAllowedName(name)) { "备份包含非法路径：$name" }
                require(name !in entries) { "备份包含重复条目：$name" }
                val limit = if (name.startsWith("images/")) MAX_IMAGE_BYTES else MAX_TOTAL_BYTES
                val content = readLimited(zip, limit, if (name.startsWith("images/")) "图片过大，单张图片不能超过 10MB" else "备份条目过大")
                total += content.size
                require(total <= MAX_TOTAL_BYTES) { "备份图片总大小不能超过 100MB" }
                entries[name] = content
                zip.closeEntry()
            }
        }
        val manifestBytes = entries[MANIFEST] ?: throw IllegalArgumentException("图片备份缺少 manifest.json")
        val manifestText = manifestBytes.toString(Charsets.UTF_8)
        val legacySnapshot = if (manifestText.startsWith(MAGIC)) {
            BackupJsonCodec.decode(manifestText.removePrefix(MAGIC).removePrefix("\n").toByteArray())
        } else null
        val snapshot = entries[BACKUP]?.let(BackupJsonCodec::decode) ?: legacySnapshot
            ?: throw IllegalArgumentException("图片备份缺少 backup.json")
        val references = if (legacySnapshot != null) legacyReferences(snapshot, entries.keys) else parseManifest(manifestBytes).references
        val imageEntries = entries.filterKeys { it.startsWith("images/") }
        require(imageEntries.isNotEmpty()) { "图片备份缺少图片文件" }
        imageEntries.keys.forEach { require(it in references.values) { "manifest 未声明图片条目：$it" } }
        references.values.forEach { require(it in imageEntries) { "manifest 图片条目缺失：$it" } }
        return RestorePlan(snapshot, imageEntries, references)
    }

    /** Replaces only references explicitly carried by the container; absent external files remain unchanged. */
    fun remapSnapshot(plan: RestorePlan, newUrisByEntry: Map<String, String>): BackupSnapshot {
        fun remap(uri: String): String = plan.imageReferences[uri]?.let(newUrisByEntry::get) ?: uri
        return plan.snapshot.copy(records = plan.snapshot.records.map { record ->
            val attachments = record.imageUris.map(::remap).distinct()
            val document = RichTextJsonCodec.decodeOrPlainText(record.richTextJson, record.note)
            val remappedDocument = document.copy(blocks = document.blocks.map { block ->
                if (block.type == RichTextBlockType.IMAGE && block.imageUri != null) block.copy(imageUri = remap(block.imageUri)) else block
            }).normalized()
            val authoritative = RichTextImages.merge(remappedDocument, attachments)
            val repaired = RichTextImages.reconcileWithAttachments(remappedDocument, authoritative)
            record.copy(
                note = repaired.plainText(),
                richTextJson = RichTextJsonCodec.encode(repaired),
                imageUri = authoritative.firstOrNull(),
                imageUris = authoritative
            )
        })
    }

    /** Recognizes the ZIP container, including containers produced by the previous exporter. */
    fun hasImageContainer(bytes: ByteArray): Boolean = runCatching {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip -> zip.nextEntry?.name == MANIFEST }
    }.getOrDefault(false)

    private data class Manifest(val references: Map<String, String>)

    private fun legacyReferences(snapshot: BackupSnapshot, names: Set<String>): Map<String, String> {
        val references = linkedMapOf<String, String>()
        snapshot.records.forEachIndexed { recordIndex, record ->
            record.imageUris.forEachIndexed { imageIndex, uri ->
                val prefix = "images/record-$recordIndex-image-$imageIndex."
                val entry = names.firstOrNull { it.startsWith(prefix) }
                    ?: throw IllegalArgumentException("图片备份缺少图片条目")
                references[uri] = entry
            }
        }
        return references
    }

    private fun parseManifest(bytes: ByteArray): Manifest {
        val root = try { JSONObject(bytes.toString(Charsets.UTF_8)) } catch (error: Exception) { throw IllegalArgumentException("图片备份 manifest 无效", error) }
        require(root.optString("magic") == MAGIC) { "不是受支持的图片备份格式" }
        require(root.optInt("version", -1) == VERSION) { "不支持的图片备份版本：${root.optInt("version", -1)}" }
        val array = root.optJSONArray("images") ?: throw IllegalArgumentException("图片备份 manifest 缺少图片列表")
        val references = linkedMapOf<String, String>()
        for (index in 0 until array.length()) {
            val image = array.getJSONObject(index)
            val uri = image.optString("uri").takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("图片备份 URI 无效")
            val entry = image.optString("entry").takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("图片备份 entry 无效")
            require(isImageName(entry)) { "图片备份包含非法图片路径" }
            require(references.put(uri, entry) == null) { "图片备份包含重复图片 URI" }
        }
        return Manifest(references)
    }

    private fun isAllowedName(name: String): Boolean = name == MANIFEST || name == BACKUP || isImageName(name)
    private fun isImageName(name: String): Boolean = imageName.matches(name) || legacyImageName.matches(name)
    private fun readLimited(input: InputStream, limit: Long, message: String): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var size = 0L
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            size += count
            require(size <= limit) { message }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
