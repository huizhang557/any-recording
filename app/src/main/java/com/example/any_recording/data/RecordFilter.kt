package com.example.any_recording.data

enum class RecordSort { UPDATED, DUE, TITLE }

data class RecordFilter(
    val query: String = "",
    val folderId: Long? = null,
    val uncategorizedOnly: Boolean = false,
    val favoritesOnly: Boolean = false,
    val sort: RecordSort = RecordSort.UPDATED
) {
    fun apply(records: List<Record>): List<Record> {
        val queryText = query.trim()
        return records.asSequence()
            .filter { !it.isTodo }
            .filter { queryText.isBlank() || it.title.contains(queryText, true) || it.note.contains(queryText, true) }
            .filter { folderId == null || it.folderId == folderId }
            .filter { !uncategorizedOnly || it.folderId == null }
            .filter { !favoritesOnly || it.favorite }
            .sortedWith(comparator())
            .toList()
    }

    private fun comparator(): Comparator<Record> = when (sort) {
        RecordSort.UPDATED -> compareByDescending<Record> { it.pinned }.thenByDescending { it.updatedAt }
        RecordSort.DUE -> compareByDescending<Record> { it.pinned }.thenBy { it.dueAt ?: Long.MAX_VALUE }.thenByDescending { it.updatedAt }
        RecordSort.TITLE -> compareByDescending<Record> { it.pinned }.thenBy { it.title.lowercase() }
    }
}
