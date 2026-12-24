package com.example.any_recording.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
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
    val records: List<BackupRecord>
) {
    val summary: BackupSummary get() = BackupSummary(folders.size, records.size, records.sumOf { it.fields.size }, records.count { it.imageUri != null })
}

data class BackupSummary(val folderCount: Int, val recordCount: Int, val fieldCount: Int, val imageUriCount: Int)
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
    val fields: List<BackupField>
)
data class BackupField(val fieldKey: String, val fieldValue: String, val sensitive: Boolean, val sortOrder: Int)

enum class BackupImportMode { MERGE, REPLACE }

/** Portable JSON payload codec. Plain JSON exports are intentionally unencrypted; callers must label this clearly. */
object BackupJsonCodec {
    private const val FORMAT_VERSION = 1

    fun encode(snapshot: BackupSnapshot): ByteArray = JSONObject().apply {
        put("formatVersion", FORMAT_VERSION)
        put("folders", JSONArray(snapshot.folders.map(::folderJson)))
        put("records", JSONArray(snapshot.records.map(::recordJson)))
    }.toString().toByteArray(Charsets.UTF_8)

    fun decode(bytes: ByteArray): BackupSnapshot = try {
        val root = JSONObject(bytes.toString(Charsets.UTF_8))
        require(root.optInt("formatVersion") == FORMAT_VERSION) { "不支持的备份数据版本" }
        val folders = root.getJSONArray("folders").mapObjects(::folderFromJson)
        val records = root.getJSONArray("records").mapObjects(::recordFromJson)
        BackupSnapshot(folders, records)
    } catch (exception: Exception) {
        throw IllegalArgumentException("备份数据无效或已损坏", exception)
    }

    private fun folderJson(folder: BackupFolder) = JSONObject().apply {
        put("exportId", folder.exportId); put("name", folder.name); put("sortOrder", folder.sortOrder); put("isSystemPreset", folder.isSystemPreset); put("locked", folder.locked); put("passwordSalt", folder.passwordSalt); put("passwordVerifier", folder.passwordVerifier)
    }
    private fun recordJson(record: BackupRecord) = JSONObject().apply {
        put("exportId", record.exportId); put("folderExportId", record.folderExportId); put("type", record.type); put("title", record.title)
        put("account", record.account); put("secret", record.secret); put("note", record.note); put("richTextJson", record.richTextJson)
        put("favorite", record.favorite); put("updatedAt", record.updatedAt); put("pinned", record.pinned); put("dueAt", record.dueAt)
        put("reminderEnabled", record.reminderEnabled); put("reminderOffsetDays", record.reminderOffsetDays); put("reminderCompleted", record.reminderCompleted)
        put("imageUri", record.imageUri); put("isTodo", record.isTodo); put("todoCompleted", record.todoCompleted)
        put("backgroundColorId", record.backgroundColorId); put("createdAt", record.createdAt); put("locked", record.locked); put("passwordSalt", record.passwordSalt); put("passwordVerifier", record.passwordVerifier)
        put("fields", JSONArray(record.fields.map { field -> JSONObject().apply { put("fieldKey", field.fieldKey); put("fieldValue", field.fieldValue); put("sensitive", field.sensitive); put("sortOrder", field.sortOrder) } }))
    }
    private fun folderFromJson(json: JSONObject) = BackupFolder(json.requiredString("exportId"), json.requiredString("name"), json.optInt("sortOrder"), json.optBoolean("isSystemPreset"), json.optBoolean("locked"), json.nullableString("passwordSalt"), json.nullableString("passwordVerifier"))
    private fun recordFromJson(json: JSONObject): BackupRecord {
        val fields = json.getJSONArray("fields").mapObjects { field -> BackupField(field.requiredString("fieldKey"), field.requiredString("fieldValue"), field.optBoolean("sensitive"), field.optInt("sortOrder")) }
        return BackupRecord(json.requiredString("exportId"), json.nullableString("folderExportId"), json.requiredString("type"), json.requiredString("title"), json.requiredString("account"), json.requiredString("secret"), json.requiredString("note"), json.nullableString("richTextJson"), json.optBoolean("favorite"), json.getLong("updatedAt"), json.optBoolean("pinned"), json.nullableLong("dueAt"), json.optBoolean("reminderEnabled"), json.optInt("reminderOffsetDays"), json.optBoolean("reminderCompleted"), json.nullableString("imageUri"), json.optBoolean("isTodo"), json.optBoolean("todoCompleted"), json.requiredString("backgroundColorId"), json.getLong("createdAt"), json.optBoolean("locked"), json.nullableString("passwordSalt"), json.nullableString("passwordVerifier"), fields)
    }
    private inline fun <T> JSONArray.mapObjects(mapper: (JSONObject) -> T): List<T> = List(length()) { index -> mapper(getJSONObject(index)) }
    private fun JSONObject.requiredString(name: String): String = getString(name).also { require(it.isNotBlank()) { "备份缺少 $name" } }
    private fun JSONObject.nullableString(name: String): String? = if (isNull(name)) null else optString(name).takeIf { it.isNotBlank() }
    private fun JSONObject.nullableLong(name: String): Long? = if (isNull(name)) null else getLong(name)
}

/** Versioned binary envelope: magic, version, salt, IV, then AES-GCM ciphertext. */
object EncryptedBackupCodec {
    private val magic = byteArrayOf('A'.code.toByte(), 'N'.code.toByte(), 'Y'.code.toByte(), 'R'.code.toByte(), 'E'.code.toByte(), 'C'.code.toByte(), '0'.code.toByte(), '1'.code.toByte())
    private const val ENVELOPE_VERSION = 1
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val KEY_BITS = 256
    private const val ITERATIONS = 210_000
    private const val MAX_CIPHERTEXT_BYTES = 32 * 1024 * 1024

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
            require(stream.readExactly(magic.size).contentEquals(magic)) { "不是随手记备份文件" }
            require(stream.readInt() == ENVELOPE_VERSION) { "不支持的备份文件版本" }
            val salt = stream.readSizedBytes(SALT_SIZE)
            val iv = stream.readSizedBytes(IV_SIZE)
            val ciphertext = stream.readSizedBytes(MAX_CIPHERTEXT_BYTES)
            crypt(Cipher.DECRYPT_MODE, ciphertext, password, salt, iv)
        }
    } catch (exception: AEADBadTagException) {
        throw IllegalArgumentException("备份密码错误或文件已损坏", exception)
    } catch (exception: GeneralSecurityException) {
        throw IllegalArgumentException("无法解密备份文件", exception)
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
