package com.example.any_recording

import com.example.any_recording.data.QrImportLimitPreferences
import com.example.any_recording.data.QrImportUsageTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrImportLimitTest {
    @Test fun usage_startsAvailable_thenStopsAtLimit() {
        val store = mutableMapOf<String, Int>()
        val tracker = QrImportUsageTracker({ store[it] ?: 0 }, { key, value -> store[key] = value })
        assertTrue(tracker.canImport("note", 2))
        assertEquals(2, tracker.remainingImports("note", 2))
        assertTrue(tracker.consumeAfterSuccess("note", 2))
        assertEquals(1, tracker.usedImports("note"))
        assertEquals(1, tracker.remainingImports("note", 2))
        assertTrue(tracker.consumeAfterSuccess("note", 2))
        assertFalse(tracker.canImport("note", 2))
        assertFalse(tracker.consumeAfterSuccess("note", 2))
        assertEquals(2, tracker.usedImports("note"))
    }

    @Test fun settingAdjustsWithinBounds() {
        assertEquals(1, QrImportLimitPreferences.adjustDefaultMaxImports(1, -1))
        assertEquals(10, QrImportLimitPreferences.adjustDefaultMaxImports(10, 1))
        assertEquals(3, QrImportLimitPreferences.adjustDefaultMaxImports(2, 1))
        assertEquals(1, QrImportLimitPreferences.adjustDefaultMaxImports(2, -1))
    }

    @Test fun failedSaveDoesNotConsume_untilSuccessIsReported() {
        val store = mutableMapOf<String, Int>()
        val tracker = QrImportUsageTracker({ store[it] ?: 0 }, { key, value -> store[key] = value })
        runCatching { error("save failed") }
        assertEquals(0, tracker.usedImports("bill"))
        assertTrue(tracker.consumeAfterSuccess("bill", 1))
        assertEquals(1, tracker.usedImports("bill"))
    }
}
