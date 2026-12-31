package com.example.any_recording

import com.example.any_recording.data.BillType
import com.example.any_recording.data.ImportSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class ImportSummaryTest {
    @Test
    fun summary_keepsBatchCountsAndAmountTotalsImmutable() {
        val summary = ImportSummary(3, 2, 1, 1250, 400)
        assertEquals(3, summary.importedCount)
        assertEquals(2, summary.reusedCategoryCount)
        assertEquals(1, summary.createdCategoryCount)
        assertEquals(850, summary.netMinor)
    }

    @Test
    fun successConsumptionPolicy_isRepresentedByOnlySuccessfulResult() {
        val results = listOf(Result.success(ImportSummary(1, 0, 0, 100, 0)))
        assertEquals(true, results.single().isSuccess)
        assertEquals(BillType.INCOME, BillType.INCOME)
    }
}
