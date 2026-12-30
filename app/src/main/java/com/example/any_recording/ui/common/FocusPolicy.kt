package com.example.any_recording.ui.common

/** Pure focus rules shared by note and dialog editors. */
object FocusPolicy {
    fun shouldFocusNewEditor(initialId: Long): Boolean = initialId == 0L

    fun shouldFocusDialogField(isFirstDisplay: Boolean, field: DialogField): Boolean =
        isFirstDisplay && field != DialogField.Search

    enum class DialogField {
        Primary,
        Search,
    }
}
