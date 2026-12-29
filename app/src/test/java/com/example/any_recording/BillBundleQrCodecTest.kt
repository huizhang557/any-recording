package com.example.any_recording

import com.example.any_recording.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BillBundleQrCodecTest {
    private val payload = BillBundleQrPayload(false, 2025, 3, listOf(
        BillBundleItem(BillType.INCOME, 1000, 1L, "工资", "收入", 2L),
        BillBundleItem(BillType.EXPENSE, 250, 2L, "餐饮", "午餐", 3L),
    ), maxImports = 2)

    @Test fun roundTrip_preservesPeriodBillsAndStatistics() {
        val decoded = BillBundleQrCodec.decode(BillBundleQrCodec.encode(payload))
        assertEquals(payload, decoded)
        assertEquals(BillTotals(1000, 250), decoded.totals)
    }

    @Test fun invalidAndOversizedPayloads_areRejected() {
        assertTrue(runCatching { BillBundleQrCodec.decode("ANYBILLS:bad") }.isFailure)
        assertTrue(runCatching { BillBundleQrCodec.encode(payload.copy(bills = listOf(BillBundleItem(BillType.EXPENSE, 1, 1, null, "x".repeat(1_001), 1)))) }.isFailure)
    }

    @Test fun futurePeriodBoundary_blocksForwardNavigation() {
        val now = LocalDate.of(2025, 3, 15)
        assertTrue(!BillingCalculator.canMoveForward(BillPeriodCursor(2025, 3, false), now))
        assertTrue(BillingCalculator.canMoveForward(BillPeriodCursor(2025, 2, false), now))
        assertTrue(!BillingCalculator.canMoveForward(BillPeriodCursor(2025, null, true), now))
        assertTrue(BillingCalculator.canMoveForward(BillPeriodCursor(2024, null, true), now))
    }
}
