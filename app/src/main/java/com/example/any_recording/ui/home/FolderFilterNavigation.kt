package com.example.any_recording.ui.home

import com.example.any_recording.data.Folder
import com.example.any_recording.data.RecordFilter

/** Returns the next folder filter index, wrapping in both directions. */
fun nextFolderFilterIndex(currentIndex: Int, delta: Int, filterCount: Int): Int {
    if (filterCount <= 0) return 0
    return ((currentIndex + delta) % filterCount + filterCount) % filterCount
}

fun folderFilterEntries(folders: List<Folder>): List<Long?> = listOf(null, Long.MIN_VALUE) + folders.map { it.id }

fun folderFilterIndex(filter: RecordFilter, folders: List<Folder>): Int {
    return when {
        filter.uncategorizedOnly -> 1
        filter.folderId != null -> folders.indexOfFirst { it.id == filter.folderId }.let { if (it >= 0) it + 2 else 0 }
        else -> 0
    }
}
