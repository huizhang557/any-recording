package com.example.any_recording

import com.example.any_recording.data.AppBillQrCodec
import com.example.any_recording.data.AppBillQrPayload
import com.example.any_recording.data.BillType
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPOutputStream

class AppBillQrCodecTest {
    private val payload = AppBillQrPayload(BillType.EXPENSE, 12345, 1_700_000_000_000L, "餐饮", "测试午餐", 1_699_000_000_000L)

    @Test fun v2RoundTrip_preservesShareMetadata() {
        val decoded = AppBillQrCodec.decode(AppBillQrCodec.encode(payload.copy(maxImports = 4)))
        assertEquals(payload.copy(maxImports = 4), decoded)
    }

    @Test fun v1Decode_usesStableFingerprintAndDefaultLimit() {
        val encoded = raw("""{"m":"AB","v":1,"t":"EXPENSE","a":20,"o":100,"g":null,"n":"旧账单","c":99}""")
        val first = AppBillQrCodec.decode(encoded)
        val second = AppBillQrCodec.decode(encoded)
        assertEquals(1, first.maxImports)
        assertEquals(first.shareId, second.shareId)
    }

    @Test fun invalidPayloads_areRejected() {
        fails { AppBillQrCodec.decode("ANYNOTE:abc") }
        fails { AppBillQrCodec.encode(payload.copy(amountMinor = 0)) }
        fails { AppBillQrCodec.encode(payload.copy(note = "x".repeat(1001))) }
        fails { AppBillQrCodec.encode(payload.copy(maxImports = 11)) }
    }

    private fun raw(json: String) = AppBillQrCodec.MAGIC + Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArrayOutputStream().also { output -> GZIPOutputStream(output).use { it.write(json.toByteArray()) } }.toByteArray())
    private fun fails(block: () -> Unit) { try { block(); fail("Expected failure") } catch (_: IllegalArgumentException) {} }
}
