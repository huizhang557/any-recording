package com.example.any_recording.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/** Portable, encrypted local backup. Image URIs are metadata only; image files are never copied. */
data class BackupSnapshot(
    val folders: List<BackupFolder>,
    val records: List<BackupRecord>,
    val categories: List<BackupBillCategory> = emptyList(),
    val bills: List<BackupBillRecord> = emptyList()
) {
    val summary: BackupSummary get() = BackupSummary(folders.size, records.size, records.sumOf { it.fields.size }, records.sumOf { it.imageUris.size }, categories.size, bills.size)
}

data class BackupSummary(val folderCount: Int, val recordCount: Int, val fieldCount: Int, val imageUriCount: Int, val categoryCount: Int = 0, val billCount: Int = 0)
data class BackupBillCategory(val exportId: String, val type: String, val name: String, val sortOrder: Int, val isSystemPreset: Boolean)
data class BackupBillRecord(val exportId: String, val type: String, val amountMinor: Long, val occurredAt: Long, val categoryExportId: String?, val note: String, val createdAt: Long, val updatedAt: Long)
data class BackupFolder(val exportId: String, val name: String, val sortOrder: Int, val isSystemPreset: Boolean, val locked: Boolean = false, val passwordSalt: String? = null, val passwordVerifier: String? = null)
data class BackupRecord(
    val exportId: String,
    val folderExportId: String?,
    val type: String,
    val title: String,
    val account: String,
    val secret: String,
    val note: String,
    val richTextJson: String?,
    val favorite: Boolean,
    val updatedAt: Long,
    val pinned: Boolean,
    val dueAt: Long?,
    val reminderEnabled: Boolean,
    val reminderOffsetDays: Int,
    val reminderCompleted: Boolean,
    val imageUri: String?,
    val isTodo: Boolean,
    val todoCompleted: Boolean,
    val backgroundColorId: String,
    val createdAt: Long,
    val locked: Boolean = false,
    val passwordSalt: String? = null,
    val passwordVerifier: String? = null,
    val fields: List<BackupField>,
    val imageUris: List<String> = listOfNotNull(imageUri)
)
data class BackupField(val fieldKey: String, val fieldValue: String, val sensitive: Boolean, val sortOrder: Int)

enum class BackupImportMode { MERGE, REPLACE }

/** Portable JSON payload codec. Plain JSON exports are intentionally unencrypted; callers must label this clearly. */
object BackupJsonCodec {
    private const val FORMAT_VERSION = 2

    fun encode(snapshot: BackupSnapshot): ByteArray = JSONObject().apply {
        put("formatVersion", FORMAT_VERSION)
        put("folders", JSONArray(snapshot.folders.map(::folderJson)))
        put("records", JSONArray(snapshot.records.map(::recordJson)))
        put("categories", JSONArray(snapshot.categories.map(::categoryJson)))
        put("bills", JSONArray(snapshot.bills.map(::billJson)))
    }.toString().toByteArray(Charsets.UTF_8)

    fun decode(bytes: ByteArray): BackupSnapshot {
        val root = try {
            JSONObject(bytes.toString(Charsets.UTF_8))
        } catch (exception: Exception) {
            throw IllegalArgumentException("备份 JSON 无效或文件已损坏", exception)
        }
        val version = try {
            root.requiredInt("formatVersion")
        } catch (exception: Exception) {
            throw IllegalArgumentException(exception.message ?: "备份缺少必要字段：formatVersion", exception)
        }
        require(version in 1..FORMAT_VERSION) { "不支持的备份数据版本：$version" }
        return try {
            val folders = root.requiredArray("folders").mapObjects(::folderFromJson)
            val records = root.requiredArray("records").mapObjects(::recordFromJson)
            val categories = root.optJSONArray("categories")?.mapObjects(::categoryFromJson).orEmpty()
            val bills = root.optJSONArray("bills")?.mapObjects(::billFromJson).orEmpty()
            BackupSnapshot(folders, records, categories, bills)
        } catch (exception: Exception) {
            if (exception is IllegalArgumentException && exception.message?.startsWith("备份缺少必要字段") == true) throw exception
            throw IllegalArgumentException("备份 JSON 无效或文件已损坏", exception)
        }
    }

    private fun categoryJson(category: BackupBillCategory) = JSONObject().apply { put("exportId", category.exportId); put("type", category.type); put("name", category.name); put("sortOrder", category.sortOrder); put("isSystemPreset", category.isSystemPreset) }
    private fun billJson(bill: BackupBillRecord) = JSONObject().apply { put("exportId", bill.exportId); put("type", bill.type); put("amountMinor", bill.amountMinor); put("occurredAt", bill.occurredAt); put("categoryExportId", bill.categoryExportId); put("note", bill.note); put("createdAt", bill.createdAt); put("updatedAt", bill.updatedAt) }
    private fun categoryFromJson(json: JSONObject) = BackupBillCategory(json.requiredNonBlankString("exportId"), json.requiredNonBlankString("type"), json.requiredNonBlankString("name"), json.optInt("sortOrder"), json.optBoolean("isSystemPreset"))
    private fun billFromJson(json: JSONObject) = BackupBillRecord(json.requiredNonBlankString("exportId"), json.requiredNonBlankString("type"), json.requiredLong("amountMinor"), json.requiredLong("occurredAt"), json.nullableString("categoryExportId"), json.requiredString("note"), json.requiredLong("createdAt"), json.requiredLong("updatedAt"))
    private fun folderJson(folder: BackupFolder) = JSONObject().apply {
        put("exportId", folder.exportId); put("name", folder.name); put("sortOrder", folder.sortOrder); put("isSystemPreset", folder.isSystemPreset); put("locked", folder.locked); put("passwordSalt", folder.passwordSalt); put("passwordVerifier", folder.passwordVerifier)
    }
    private fun recordJson(record: BackupRecord) = JSONObject().apply {
        put("exportId", record.exportId); put("folderExportId", record.folderExportId); put("type", record.type); put("title", record.title)
        put("account", record.account); put("secret", record.secret); put("note", record.note); put("richTextJson", record.richTextJson)
        put("favorite", record.favorite); put("updatedAt", record.updatedAt); put("pinned", record.pinned); put("dueAt", record.dueAt)
        put("reminderEnabled", record.reminderEnabled); put("reminderOffsetDays", record.reminderOffsetDays); put("reminderCompleted", record.reminderCompleted)
        put("imageUri", record.imageUris.firstOrNull()); put("imageUris", JSONArray(record.imageUris)); put("isTodo", record.isTodo); put("todoCompleted", record.todoCompleted)
        put("backgroundColorId", record.backgroundColorId); put("createdAt", record.createdAt); put("locked", record.locked); put("passwordSalt", record.passwordSalt); put("passwordVerifier", record.passwordVerifier)
        put("fields", JSONArray(record.fields.map { field -> JSONObject().apply { put("fieldKey", field.fieldKey); put("fieldValue", field.fieldValue); put("sensitive", field.sensitive); put("sortOrder", field.sortOrder) } }))
    }
    private fun folderFromJson(json: JSONObject) = BackupFolder(json.requiredNonBlankString("exportId"), json.requiredNonBlankString("name"), json.optInt("sortOrder"), json.optBoolean("isSystemPreset"), json.optBoolean("locked"), json.nullableString("passwordSalt"), json.nullableString("passwordVerifier"))
    private fun recordFromJson(json: JSONObject): BackupRecord {
        val fields = json.requiredArray("fields").mapObjects { field -> BackupField(field.requiredNonBlankString("fieldKey"), field.requiredString("fieldValue"), field.optBoolean("sensitive"), field.optInt("sortOrder")) }
        val legacyImageUri = json.nullableString("imageUri")
        val imageUris = json.optJSONArray("imageUris")?.mapStrings()?.filter { it.isNotBlank() }?.distinct().orEmpty()
            .ifEmpty { listOfNotNull(legacyImageUri) }
        return BackupRecord(json.requiredNonBlankString("exportId"), json.nullableString("folderExportId"), json.requiredNonBlankString("type"), json.requiredString("title"), json.requiredString("account"), json.requiredString("secret"), json.requiredString("note"), json.nullableString("richTextJson"), json.optBoolean("favorite"), json.requiredLong("updatedAt"), json.optBoolean("pinned"), json.nullableLong("dueAt"), json.optBoolean("reminderEnabled"), json.optInt("reminderOffsetDays"), json.optBoolean("reminderCompleted"), imageUris.firstOrNull(), json.optBoolean("isTodo"), json.optBoolean("todoCompleted"), json.requiredNonBlankString("backgroundColorId"), json.requiredLong("createdAt"), json.optBoolean("locked"), json.nullableString("passwordSalt"), json.nullableString("passwordVerifier"), fields, imageUris)
    }
    private inline fun <T> JSONArray.mapObjects(mapper: (JSONObject) -> T): List<T> = List(length()) { index -> mapper(getJSONObject(index)) }
    private fun JSONArray.mapStrings(): List<String> = List(length()) { index -> getString(index) }
    private fun JSONObject.requiredArray(name: String): JSONArray = if (has(name) && !isNull(name)) getJSONArray(name) else throw IllegalArgumentException("备份缺少必要字段：$name")
    private fun JSONObject.requiredString(name: String): String = if (has(name) && !isNull(name)) getString(name) else throw IllegalArgumentException("备份缺少必要字段：$name")
    private fun JSONObject.requiredNonBlankString(name: String): String = requiredString(name).also { require(it.isNotBlank()) { "备份缺少必要字段：$name" } }
    private fun JSONObject.requiredInt(name: String): Int = if (has(name) && !isNull(name)) getInt(name) else throw IllegalArgumentException("备份缺少必要字段：$name")
    private fun JSONObject.requiredLong(name: String): Long = if (has(name) && !isNull(name)) getLong(name) else throw IllegalArgumentException("备份缺少必要字段：$name")
    private fun JSONObject.nullableString(name: String): String? = if (!has(name) || isNull(name)) null else getString(name).takeIf { it.isNotBlank() }
    private fun JSONObject.nullableLong(name: String): Long? = if (!has(name) || isNull(name)) null else getLong(name)
}

/** Versioned binary envelope: magic, version, salt, IV, then AES-GCM ciphertext. */
object EncryptedBackupCodec {
    private val magic = byteArrayOf('A'.code.toByte(), 'N'.code.toByte(), 'Y'.code.toByte(), 'R'.code.toByte(), 'E'.code.toByte(), 'C'.code.toByte(), '0'.code.toByte(), '1'.code.toByte())
    private const val ENVELOPE_VERSION = 1
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val KEY_BITS = 256
    private const val ITERATIONS = 210_000
    private const val MAX_CIPHERTEXT_BYTES = 120 * 1024 * 1024

    /** Returns true only for the versioned encrypted backup envelope. */
    fun hasMagic(bytes: ByteArray): Boolean = bytes.size >= magic.size &&
        bytes.copyOfRange(0, magic.size).contentEquals(magic)

    fun write(output: OutputStream, plaintext: ByteArray, password: CharArray) {
        require(password.size >= 8) { "备份密码至少需要 8 位" }
        val salt = ByteArray(SALT_SIZE).also(SecureRandom()::nextBytes)
        val iv = ByteArray(IV_SIZE).also(SecureRandom()::nextBytes)
        val ciphertext = crypt(Cipher.ENCRYPT_MODE, plaintext, password, salt, iv)
        DataOutputStream(output).use { stream ->
            stream.write(magic); stream.writeInt(ENVELOPE_VERSION); stream.writeInt(salt.size); stream.write(salt); stream.writeInt(iv.size); stream.write(iv); stream.writeInt(ciphertext.size); stream.write(ciphertext)
        }
    }

    fun read(input: InputStream, password: CharArray): ByteArray = try {
        DataInputStream(input).use { stream ->
            require(stream.readExactly(magic.size).contentEquals(magic)) { "非本应用加密备份文件" }
            val envelopeVersion = stream.readInt()
            require(envelopeVersion == ENVELOPE_VERSION) { "不支持的备份文件版本：$envelopeVersion" }
            val salt = stream.readSizedBytes(SALT_SIZE)
            val iv = stream.readSizedBytes(IV_SIZE)
            val ciphertext = stream.readSizedBytes(MAX_CIPHERTEXT_BYTES)
            crypt(Cipher.DECRYPT_MODE, ciphertext, password, salt, iv)
        }
    } catch (exception: AEADBadTagException) {
        throw IllegalArgumentException("备份密码错误或文件已损坏", exception)
    } catch (exception: GeneralSecurityException) {
        throw IllegalArgumentException("无法解密备份文件", exception)
    } catch (exception: IOException) {
        throw IllegalArgumentException("非本应用加密备份文件或文件已损坏", exception)
    }

    private fun DataInputStream.readSizedBytes(maxSize: Int): ByteArray {
        val size = readInt(); require(size in 1..maxSize) { "备份文件长度无效" }
        return readExactly(size)
    }
    private fun DataInputStream.readExactly(size: Int): ByteArray {
        val bytes = ByteArray(size)
        readFully(bytes)
        return bytes
    }
    private fun crypt(mode: Int, input: ByteArray, password: CharArray, salt: ByteArray, iv: ByteArray): ByteArray {
        val key = PBEKeySpec(password, salt, ITERATIONS, KEY_BITS).let { spec -> try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword() } }
        return Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, javax.crypto.spec.SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv)) }.doFinal(input)
    }
}
