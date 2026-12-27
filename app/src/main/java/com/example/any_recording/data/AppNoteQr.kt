package com.example.any_recording.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class AppNoteQrField(val key: String, val value: String, val sensitive: Boolean)

data class AppNoteQrPayload(
    val type: String = "note",
    val title: String,
    val note: String,
    val richTextJson: String?,
    val folderName: String?,
    val fields: List<AppNoteQrField>,
    val dueAt: Long?,
    val reminderEnabled: Boolean,
    val reminderOffsetDays: Int,
    val reminderCompleted: Boolean,
    val isTodo: Boolean,
    val todoCompleted: Boolean,
    val favorite: Boolean,
    val pinned: Boolean,
    val backgroundColorId: String,
    val createdAt: Long,
    val locked: Boolean,
    val passwordSalt: String?,
    val passwordVerifier: String?
)

object AppNoteQrCodec {
    const val MAGIC = "ANYNOTE:"
    const val VERSION = 1
    const val MAX_QR_BYTES = 2_200
    const val MAX_DECOMPRESSED_BYTES = 128 * 1_024
    private const val MAX_TEXT = 50_000
    private const val MAX_SHORT_TEXT = 500
    private const val MAX_FIELDS = 50

    fun encode(payload: AppNoteQrPayload): String {
        validate(payload)
        val json = JSONObject().apply {
            put("m", "AN"); put("v", VERSION); put("t", payload.type); put("ti", payload.title); put("n", payload.note)
            putNullable("r", payload.richTextJson); putNullable("f", payload.folderName)
            put("x", JSONArray().apply { payload.fields.forEach { field -> put(JSONObject().put("k", field.key).put("v", field.value).put("s", field.sensitive)) } })
            putNullable("d", payload.dueAt); put("re", payload.reminderEnabled); put("ro", payload.reminderOffsetDays); put("rc", payload.reminderCompleted)
            put("to", payload.isTodo); put("tc", payload.todoCompleted); put("fa", payload.favorite); put("p", payload.pinned)
            put("b", payload.backgroundColorId); put("c", payload.createdAt); put("l", payload.locked)
            putNullable("ps", payload.passwordSalt); putNullable("pv", payload.passwordVerifier)
        }.toString().toByteArray(Charsets.UTF_8)
        val compressed = ByteArrayOutputStream().also { output -> GZIPOutputStream(output).use { it.write(json) } }.toByteArray()
        val encoded = MAGIC + Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)
        require(encoded.toByteArray(Charsets.UTF_8).size <= MAX_QR_BYTES) { "内容过长，无法使用单个二维码分享" }
        return encoded
    }

    fun decode(encoded: String): AppNoteQrPayload {
        require(encoded.startsWith(MAGIC)) { "不是有效的随手记便签二维码" }
        val compressed = runCatching { Base64.getUrlDecoder().decode(encoded.removePrefix(MAGIC)) }
            .getOrElse { throw IllegalArgumentException("不是有效的随手记便签二维码") }
        require(compressed.size <= MAX_QR_BYTES) { "二维码内容超过安全限制" }
        val jsonBytes = boundedGunzip(compressed)
        val json = runCatching { JSONObject(jsonBytes.toString(Charsets.UTF_8)) }
            .getOrElse { throw IllegalArgumentException("二维码内容格式无效") }
        require(json.optString("m") == "AN") { "不是有效的随手记便签二维码" }
        require(json.optInt("v", -1) == VERSION) { "不支持的二维码版本" }
        val fieldArray = json.optJSONArray("x") ?: JSONArray()
        require(fieldArray.length() <= MAX_FIELDS) { "自定义字段数量超过限制" }
        val payload = AppNoteQrPayload(
            type = json.optString("t", "note"), title = json.getString("ti"), note = json.getString("n"),
            richTextJson = json.nullableString("r"), folderName = json.nullableString("f"),
            fields = List(fieldArray.length()) { index -> fieldArray.getJSONObject(index).let { AppNoteQrField(it.getString("k"), it.getString("v"), it.optBoolean("s")) } },
            dueAt = json.nullableLong("d"), reminderEnabled = json.optBoolean("re"), reminderOffsetDays = json.optInt("ro"), reminderCompleted = json.optBoolean("rc"),
            isTodo = json.optBoolean("to"), todoCompleted = json.optBoolean("tc"), favorite = json.optBoolean("fa"), pinned = json.optBoolean("p"),
            backgroundColorId = json.optString("b", BackgroundColorId.DEFAULT), createdAt = json.optLong("c"), locked = json.optBoolean("l"),
            passwordSalt = json.nullableString("ps"), passwordVerifier = json.nullableString("pv")
        )
        validate(payload)
        return payload
    }

    fun fromRecord(record: Record, folderName: String?, fields: List<RecordField>) = AppNoteQrPayload(
        type = record.type, title = record.title, note = record.note, richTextJson = record.richTextJson,
        folderName = folderName, fields = fields.map { AppNoteQrField(it.fieldKey, it.fieldValue, it.sensitive) },
        dueAt = record.dueAt, reminderEnabled = record.reminderEnabled, reminderOffsetDays = record.reminderOffsetDays,
        reminderCompleted = record.reminderCompleted, isTodo = record.isTodo, todoCompleted = record.todoCompleted,
        favorite = record.favorite, pinned = record.pinned, backgroundColorId = record.backgroundColorId, createdAt = record.createdAt,
        locked = record.locked, passwordSalt = record.passwordSalt, passwordVerifier = record.passwordVerifier
    )

    fun toNewRecord(payload: AppNoteQrPayload, folderId: Long?, nowMillis: Long = System.currentTimeMillis()) = Record(
        exportId = UUID.randomUUID().toString(), type = payload.type, title = payload.title, note = payload.note,
        richTextJson = payload.richTextJson, favorite = payload.favorite, updatedAt = nowMillis, pinned = payload.pinned,
        dueAt = payload.dueAt, reminderEnabled = payload.reminderEnabled, reminderOffsetDays = payload.reminderOffsetDays,
        reminderCompleted = payload.reminderCompleted, folderId = folderId, imageUri = null, isTodo = payload.isTodo,
        todoCompleted = payload.todoCompleted, backgroundColorId = payload.backgroundColorId, createdAt = payload.createdAt,
        locked = payload.locked, passwordSalt = payload.passwordSalt, passwordVerifier = payload.passwordVerifier
    )

    private fun validate(payload: AppNoteQrPayload) {
        require(payload.type.length <= 50 && payload.title.length <= MAX_SHORT_TEXT && payload.note.length <= MAX_TEXT) { "便签文本超过限制" }
        require((payload.richTextJson?.length ?: 0) <= MAX_TEXT && (payload.folderName?.length ?: 0) <= MAX_SHORT_TEXT) { "便签内容超过限制" }
        require(payload.fields.size <= MAX_FIELDS && payload.fields.all { it.key.length <= MAX_SHORT_TEXT && it.value.length <= MAX_TEXT }) { "自定义字段超过限制" }
        require(payload.reminderOffsetDays in setOf(0, 3, 7, 30)) { "提醒设置无效" }
        require(payload.backgroundColorId in BackgroundColorId.entries) { "背景颜色无效" }
        require((payload.passwordSalt?.length ?: 0) <= MAX_SHORT_TEXT && (payload.passwordVerifier?.length ?: 0) <= MAX_SHORT_TEXT) { "访问锁数据超过限制" }
    }

    private fun boundedGunzip(compressed: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(compressed)).use { input ->
            val buffer = ByteArray(4_096)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= MAX_DECOMPRESSED_BYTES) { "二维码解压后内容超过安全限制" }
                output.write(buffer, 0, count)
            }
        }
        return output.toByteArray()
    }

    private fun JSONObject.putNullable(key: String, value: Any?) { put(key, value ?: JSONObject.NULL) }
    private fun JSONObject.nullableString(key: String): String? = if (isNull(key)) null else getString(key)
    private fun JSONObject.nullableLong(key: String): Long? = if (isNull(key)) null else getLong(key)
}
