package com.example.any_recording.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class BillBundleItem(val type: String, val amountMinor: Long, val occurredAt: Long, val categoryName: String?, val note: String, val createdAt: Long)
data class BillBundleQrPayload(val annual: Boolean, val year: Int, val month: Int?, val bills: List<BillBundleItem>, val shareId: String = UUID.randomUUID().toString(), val maxImports: Int = QrImportLimitPreferences.DEFAULT_MAX_IMPORTS) {
    val totals: BillTotals get() = BillingCalculator.totals(bills.map { BillRecord(type = it.type, amountMinor = it.amountMinor, occurredAt = it.occurredAt) })
    val periodLabel: String get() = if (annual) "${year}年" else "${year}年${month}月"
}

/** Versioned, local-only bundle QR format. No local database IDs are exported. */
object BillBundleQrCodec {
    const val MAGIC = "ANYBILLS:"
    const val VERSION = 1
    const val MAX_QR_BYTES = 2_200
    const val MAX_DECOMPRESSED_BYTES = 64 * 1_024
    const val MAX_BILLS = 500
    private const val MAX_TEXT = 1_000

    fun encode(payload: BillBundleQrPayload): String {
        validate(payload, true)
        val json = JSONObject().apply {
            put("m", "ABS"); put("v", VERSION); put("an", payload.annual); put("y", payload.year)
            payload.month?.let { put("mo", it) } ?: put("mo", JSONObject.NULL)
            put("sid", payload.shareId); put("mi", payload.maxImports)
            put("b", JSONArray(payload.bills.map { bill -> JSONObject().apply { put("t", bill.type); put("a", bill.amountMinor); put("o", bill.occurredAt); put("g", bill.categoryName ?: JSONObject.NULL); put("n", bill.note); put("c", bill.createdAt) } }))
        }.toString().toByteArray(Charsets.UTF_8)
        val compressed = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(json) } }.toByteArray()
        val encoded = MAGIC + Base64.getUrlEncoder().withoutPadding().encodeToString(compressed)
        require(encoded.toByteArray().size <= MAX_QR_BYTES) { "账单集合内容过长，无法使用单个二维码分享" }
        return encoded
    }

    fun decode(encoded: String): BillBundleQrPayload {
        require(encoded.startsWith(MAGIC)) { "不是有效的账单集合二维码" }
        val compressed = runCatching { Base64.getUrlDecoder().decode(encoded.removePrefix(MAGIC)) }.getOrElse { throw IllegalArgumentException("二维码内容格式无效") }
        require(compressed.size <= MAX_QR_BYTES) { "二维码内容超过安全限制" }
        val json = runCatching { JSONObject(boundedGunzip(compressed).toString(Charsets.UTF_8)) }.getOrElse { throw IllegalArgumentException("二维码内容格式无效") }
        require(json.optString("m") == "ABS" && json.optInt("v", -1) == VERSION) { "不支持的账单集合二维码版本" }
        val array = json.optJSONArray("b") ?: throw IllegalArgumentException("账单集合为空或格式无效")
        val payload = BillBundleQrPayload(json.getBoolean("an"), json.getInt("y"), if (json.isNull("mo")) null else json.getInt("mo"), List(array.length()) { index -> array.getJSONObject(index).let { bill -> BillBundleItem(bill.getString("t"), bill.getLong("a"), bill.getLong("o"), if (bill.isNull("g")) null else bill.getString("g"), bill.getString("n"), bill.getLong("c")) } }, json.getString("sid"), json.getInt("mi"))
        validate(payload, true)
        return payload
    }

    private fun validate(payload: BillBundleQrPayload, metadata: Boolean) {
        require(payload.year in 1..9999 && (payload.annual || payload.month in 1..12)) { "账单周期无效" }
        require(payload.bills.size in 1..MAX_BILLS) { "账单数量无效或超过限制" }
        require(payload.maxImports in QrImportLimitPreferences.MIN_IMPORTS..QrImportLimitPreferences.MAX_IMPORTS) { "二维码导入次数无效" }
        if (metadata) require(runCatching { UUID.fromString(payload.shareId) }.isSuccess) { "二维码分享标识无效" }
        payload.bills.forEach { bill -> require(bill.type in BillType.entries && bill.amountMinor > 0 && bill.note.length <= MAX_TEXT && (bill.categoryName?.length ?: 0) <= MAX_TEXT) { "账单集合中包含无效账单" } }
    }

    private fun boundedGunzip(compressed: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(compressed)).use { input ->
            val buffer = ByteArray(4096)
            while (true) { val count = input.read(buffer); if (count < 0) break; require(output.size() + count <= MAX_DECOMPRESSED_BYTES) { "二维码解压后内容超过安全限制" }; output.write(buffer, 0, count) }
        }
        return output.toByteArray()
    }
}
