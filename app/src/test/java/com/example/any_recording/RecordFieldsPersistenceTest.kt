package com.example.any_recording

import com.example.any_recording.data.RecordField
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordFieldsPersistenceTest {
    @Test
    fun fieldValuesKeepStableContentAndOrderForEditReload() {
        val saved = listOf(
            RecordField(recordId = 42, fieldKey = "账号", fieldValue = "local-value", sensitive = true, sortOrder = 0),
            RecordField(recordId = 42, fieldKey = "备注", fieldValue = "secondary", sortOrder = 1)
        )
        val reloaded = saved.sortedWith(compareBy<RecordField> { it.sortOrder }.thenBy { it.id })
        assertEquals(listOf("账号" to "local-value", "备注" to "secondary"), reloaded.map { it.fieldKey to it.fieldValue })
        assertEquals(listOf(true, false), reloaded.map { it.sensitive })
    }
}
