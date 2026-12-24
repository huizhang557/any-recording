package com.example.any_recording.data

enum class RecordSort { UPDATED, CREATED, DUE, TITLE }

data class RecordFilter(
    val query: String = "",
    val folderId: Long? = null,
    val uncategorizedOnly: Boolean = false,
    val favoritesOnly: Boolean = false,
    val sort: RecordSort = RecordSort.UPDATED,
    val ascending: Boolean = false
) {
    fun apply(records: List<Record>): List<Record> {
        val queryText = query.trim()
        val filtered = records.asSequence()
            .filter { !it.isTodo }
            .filter { queryText.isBlank() || it.title.contains(queryText, true) || it.note.contains(queryText, true) }
            .filter { folderId == null || it.folderId == folderId }
            .filter { !uncategorizedOnly || it.folderId == null }
            .filter { !favoritesOnly || it.favorite }
        return filtered.sortedWith(comparator()).toList()
    }

    private fun comparator(): Comparator<Record> {
        val primary = when (sort) {
            RecordSort.UPDATED -> compareBy<Record> { it.updatedAt }
            RecordSort.CREATED -> compareBy<Record> { it.createdAt }
            RecordSort.DUE -> compareBy<Record> { it.dueAt ?: Long.MAX_VALUE }
            RecordSort.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        }
        return if (ascending) compareByDescending<Record> { it.pinned }.then(primary)
        else compareByDescending<Record> { it.pinned }.then(primary.reversed())
    }
}
