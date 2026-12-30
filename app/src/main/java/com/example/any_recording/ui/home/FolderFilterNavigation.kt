package com.example.any_recording.ui.home

import com.example.any_recording.data.Folder
import com.example.any_recording.data.FolderSwipeDirection
import com.example.any_recording.data.RecordFilter

/** Maps a physical swipe to the configured folder navigation delta. */
fun folderNavigationDelta(swipeDelta: Int, direction: FolderSwipeDirection): Int =
    if (direction == FolderSwipeDirection.LEFT_TO_NEXT) -swipeDelta else swipeDelta

/** Returns the next folder filter index, clamped to the available entries. */
fun nextFolderFilterIndex(currentIndex: Int, delta: Int, filterCount: Int): Int {
    if (filterCount <= 0) return 0
    return (currentIndex + delta).coerceIn(0, filterCount - 1)
}

/** Returns the single folder delta emitted after a completed horizontal gesture. */
fun folderSwipeDelta(totalX: Float, totalY: Float, threshold: Float = 64f): Int? {
    if (kotlin.math.abs(totalX) < threshold || kotlin.math.abs(totalX) <= kotlin.math.abs(totalY)) return null
    return if (totalX < 0f) -1 else 1
}

fun folderFilterEntries(folders: List<Folder>): List<Long?> = listOf(null, Long.MIN_VALUE) + folders.map { it.id }

fun folderFilterIndex(filter: RecordFilter, folders: List<Folder>): Int {
    return when {
        filter.uncategorizedOnly -> 1
        filter.folderId != null -> folders.indexOfFirst { it.id == filter.folderId }.let { if (it >= 0) it + 2 else 0 }
        else -> 0
    }
}
