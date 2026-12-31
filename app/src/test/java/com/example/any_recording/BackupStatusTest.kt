package com.example.any_recording

import com.example.any_recording.data.BackupSnapshot
import com.example.any_recording.ui.home.backupSummaryText
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupStatusTest {
    @Test
    fun backupSummaryText_containsAllImportCounts() {
        val snapshot = BackupSnapshot(
            folders = emptyList(),
            records = emptyList(),
            categories = listOf(
                com.example.any_recording.data.BackupBillCategory("category-1", "expense", "日常", 0, false)
            ),
            bills = listOf(
                com.example.any_recording.data.BackupBillRecord("bill-1", "expense", 100L, 1L, null, "午餐", 1L, 1L)
            )
        )

        assertEquals("记录 0 条、文件夹 0 个、字段 0 个、账单 1 条、账单分类 1 个", backupSummaryText(snapshot))
    }
}
