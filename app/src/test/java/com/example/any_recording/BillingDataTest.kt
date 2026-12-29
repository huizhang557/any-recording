package com.example.any_recording

import com.example.any_recording.data.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

class BillingDataTest {
    @Test fun amountParsing_rejectsInvalidAndUsesMinorUnits() { assertEquals(1234L, BillingCalculator.parseAmountMinor("12.34")); assertEquals(null, BillingCalculator.parseAmountMinor("0")); assertEquals(null, BillingCalculator.parseAmountMinor("abc")) }
    @Test fun monthlyFilter_andTotalsRespectLocalBoundary() {
        val zone = ZoneId.of("Asia/Shanghai"); val period = BillingCalculator.period(2025, 2, zone)
        val bills = listOf(BillRecord(type = BillType.INCOME, amountMinor = 500, occurredAt = period.startInclusive), BillRecord(type = BillType.EXPENSE, amountMinor = 200, occurredAt = period.endExclusive - 1), BillRecord(type = BillType.EXPENSE, amountMinor = 999, occurredAt = period.endExclusive))
        val filtered = BillingCalculator.filter(bills, emptyList(), period, null, null, "")
        assertEquals(2, filtered.size); assertEquals(BillTotals(500, 200), BillingCalculator.totals(filtered))
    }
    @Test fun backupVersionOne_decodesWithEmptyBills() {
        val json = "{\"formatVersion\":1,\"folders\":[],\"records\":[]}"
        val snapshot = BackupJsonCodec.decode(json.toByteArray())
        assertTrue(snapshot.bills.isEmpty()); assertTrue(snapshot.categories.isEmpty())
    }
    @Test fun backupVersionTwo_roundTripsBills() {
        val snapshot = BackupSnapshot(emptyList(), emptyList(), listOf(BackupBillCategory("c", BillType.EXPENSE, "餐饮", 0, true)), listOf(BackupBillRecord("b", BillType.EXPENSE, 123, 1L, "c", "午餐", 1L, 2L)))
        assertEquals(snapshot, BackupJsonCodec.decode(BackupJsonCodec.encode(snapshot)))
    }
}
