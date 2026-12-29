package com.example.any_recording.data

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class AppBillQrPayload(
    val type: String,
    val amountMinor: Long,
    val occurredAt: Long,
    val categoryName: String?,
    val note: String,
    val createdAt: Long,
    val shareId: String = UUID.randomUUID().toString(),
    val maxImports: Int = QrImportLimitPreferences.DEFAULT_MAX_IMPORTS
)

/** Isolated, versioned bill QR payload. It deliberately excludes local IDs and note lock data. */
object AppBillQrCodec {
    const val MAGIC = "ANYBILL:"
    const val VERSION = 2
    private const val LEGACY_VERSION = 1
    const val MAX_QR_BYTES = 2_200
    const val MAX_DECOMPRESSED_BYTES = 16 * 1_024
    private const val MAX_TEXT = 1_000

    fun encode(payload: AppBillQrPayload): String {
        validate(payload, requireShareMetadata = true)
        val bytes = JSONObject().apply {
            put("m", "AB"); put("v", VERSION); put("t", payload.type); put("a", payload.amountMinor); put("o", payload.occurredAt)
            put("g", payload.categoryName ?: JSONObject.NULL); put("n", payload.note); put("c", payload.createdAt)
            put("sid", payload.shareId); put("mi", payload.maxImports)
        }.toString().toByteArray(Charsets.UTF_8)
        val compressed = ByteArrayOutputStream().also { output -> GZIPOutputStream(output).use { it.write(bytes) } }.toByteArray()
        return (MAGIC + Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)).also { require(it.toByteArray().size <= MAX_QR_BYTES) { "账单内容过长，无法使用单个二维码分享" } }
    }

    fun decode(encoded: String): AppBillQrPayload {
        require(encoded.startsWith(MAGIC)) { "不是有效的账单二维码" }
        val compressed = runCatching { Base64.getUrlDecoder().decode(encoded.removePrefix(MAGIC)) }.getOrElse { throw IllegalArgumentException("不是有效的账单二维码") }
        require(compressed.size <= MAX_QR_BYTES) { "二维码内容超过安全限制" }
        val jsonBytes = boundedGunzip(compressed)
        val json = runCatching { JSONObject(jsonBytes.toString(Charsets.UTF_8)) }.getOrElse { throw IllegalArgumentException("二维码内容格式无效") }
        require(json.optString("m") == "AB") { "不是有效的账单二维码" }
        val version = json.optInt("v", -1)
        require(version == LEGACY_VERSION || version == VERSION) { "不支持的账单二维码版本" }
        val payload = AppBillQrPayload(
            type = json.getString("t"), amountMinor = json.getLong("a"), occurredAt = json.getLong("o"),
            categoryName = if (json.isNull("g")) null else json.getString("g"), note = json.getString("n"), createdAt = json.getLong("c"),
            shareId = if (version == LEGACY_VERSION) fingerprint(jsonBytes) else json.getString("sid"),
            maxImports = if (version == LEGACY_VERSION) QrImportLimitPreferences.DEFAULT_MAX_IMPORTS else json.getInt("mi")
        )
        validate(payload, requireShareMetadata = version == VERSION)
        return payload
    }

    fun fromBill(bill: BillRecord, categoryName: String?, maxImports: Int = QrImportLimitPreferences.DEFAULT_MAX_IMPORTS) =
        AppBillQrPayload(bill.type, bill.amountMinor, bill.occurredAt, categoryName, bill.note, bill.createdAt, maxImports = maxImports)

    private fun validate(payload: AppBillQrPayload, requireShareMetadata: Boolean) {
        require(payload.type in BillType.entries && payload.amountMinor > 0 && payload.note.length <= MAX_TEXT && (payload.categoryName?.length ?: 0) <= MAX_TEXT) { "账单二维码数据无效" }
        require(payload.maxImports in QrImportLimitPreferences.MIN_IMPORTS..QrImportLimitPreferences.MAX_IMPORTS) { "二维码导入次数无效" }
        if (requireShareMetadata) require(runCatching { UUID.fromString(payload.shareId) }.isSuccess) { "二维码分享标识无效" }
    }

    private fun fingerprint(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun boundedGunzip(compressed: ByteArray): ByteArray {
        val output = ByteArrayOutputStream(); GZIPInputStream(ByteArrayInputStream(compressed)).use { input -> val buffer = ByteArray(4096); while (true) { val count = input.read(buffer); if (count < 0) break; require(output.size() + count <= MAX_DECOMPRESSED_BYTES) { "二维码解压后内容超过安全限制" }; output.write(buffer, 0, count) } }; return output.toByteArray()
    }
}
