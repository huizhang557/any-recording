package com.example.any_recording.data

import java.util.concurrent.TimeUnit

enum class DueFilter { ALL, OVERDUE, WITHIN_SEVEN_DAYS }
enum class RecordSort { UPDATED, DUE, TITLE }

data class RecordFilter(
    val query: String = "",
    val type: RecordType? = null,
    val favoritesOnly: Boolean = false,
    val pinnedOnly: Boolean = false,
    val dueFilter: DueFilter = DueFilter.ALL,
    val sort: RecordSort = RecordSort.UPDATED
) {
    fun apply(records: List<Record>, now: Long = System.currentTimeMillis()): List<Record> {
        val queryText = query.trim()
        return records.asSequence()
            .filter { record -> queryText.isBlank() || record.title.contains(queryText, ignoreCase = true) }
            .filter { record -> type == null || record.type == type.id }
            .filter { record -> !favoritesOnly || record.favorite }
            .filter { record -> !pinnedOnly || record.pinned }
            .filter { record -> dueFilter.matches(record.dueAt, now) }
            .sortedWith(comparator())
            .toList()
    }

    private fun comparator(): Comparator<Record> = when (sort) {
        RecordSort.UPDATED -> compareByDescending<Record> { it.pinned }.thenByDescending { it.updatedAt }
        RecordSort.DUE -> compareByDescending<Record> { it.pinned }.thenBy { it.dueAt ?: Long.MAX_VALUE }.thenByDescending { it.updatedAt }
        RecordSort.TITLE -> compareByDescending<Record> { it.pinned }.thenBy { it.title.lowercase() }
    }
}

fun DueFilter.matches(dueAt: Long?, now: Long): Boolean = when (this) {
    DueFilter.ALL -> true
    DueFilter.OVERDUE -> dueAt != null && dueAt < now
    DueFilter.WITHIN_SEVEN_DAYS -> dueAt != null && dueAt in now..(now + TimeUnit.DAYS.toMillis(7))
}

fun reminderTriggerAt(dueAt: Long, offsetDays: Int, now: Long): Long =
    maxOf(now + TimeUnit.SECONDS.toMillis(10), dueAt - TimeUnit.DAYS.toMillis(offsetDays.toLong()))
