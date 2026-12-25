package com.example.any_recording.data

const val MAX_PINNED_RECORDS = 5

/** Selects the oldest currently pinned record to evict when adding another pin. */
object PinnedNotesPolicy {
    fun oldestPinnedRecordId(records: List<Record>): Long? = records
        .asSequence()
        .filter { it.pinned }
        .minWithOrNull(compareBy<Record> { it.updatedAt }.thenBy { it.id })
        ?.id
}
