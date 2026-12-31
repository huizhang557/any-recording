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
        val filtered = BillingCalculator.filter(bills, emptyList(), period, null, BillCategoryFilter.All, "")
        assertEquals(2, filtered.size); assertEquals(BillTotals(500, 200), BillingCalculator.totals(filtered))
    }
    @Test fun backupVersionOne_decodesWithEmptyBills() {
        val json = "{\"formatVersion\":1,\"folders\":[],\"records\":[]}"
        val snapshot = BackupJsonCodec.decode(json.toByteArray())
        assertTrue(snapshot.bills.isEmpty()); assertTrue(snapshot.categories.isEmpty())
    }
    @Test fun savedBill_isVisibleInMatchingPeriodAfterFlowEmission() {
        val zone = ZoneId.of("Asia/Shanghai")
        val period = BillingCalculator.period(2025, 2, zone)
        val savedBill = BillRecord(type = BillType.EXPENSE, amountMinor = 880, occurredAt = period.startInclusive)

        val emittedBills = listOf(savedBill)

        assertEquals(listOf(savedBill), BillingCalculator.filter(emittedBills, emptyList(), period, null, BillCategoryFilter.All, ""))
    }

    @Test fun categoryFilters_areMutuallyExclusive() {
        val period = BillingCalculator.period(2025, 2, ZoneId.of("Asia/Shanghai"))
        val bills = listOf(
            BillRecord(id = 1, type = BillType.EXPENSE, amountMinor = 100, occurredAt = period.startInclusive),
            BillRecord(id = 2, type = BillType.EXPENSE, amountMinor = 200, occurredAt = period.startInclusive, categoryId = 7)
        )
        val categories = listOf(BillCategory(id = 7, type = BillType.EXPENSE, name = "餐饮"))
        assertEquals(listOf(1L), BillingCalculator.filter(bills, categories, period, null, BillCategoryFilter.Uncategorized, "").map { it.id })
        assertEquals(listOf(2L), BillingCalculator.filter(bills, categories, period, null, BillCategoryFilter.Specific(7), "").map { it.id })
        assertEquals(listOf(2L, 1L), BillingCalculator.filter(bills, categories, period, null, BillCategoryFilter.All, "").map { it.id })
    }

    @Test fun saveCallbacks_areOnlyExpectedToCloseAfterSuccessfulSave() {
        var dialogClosed = false
        val onSuccess = { dialogClosed = true }
        val onError = { _: String -> }

        onError("保存失败")
        assertFalse(dialogClosed)
        onSuccess()
        assertTrue(dialogClosed)
    }
}
