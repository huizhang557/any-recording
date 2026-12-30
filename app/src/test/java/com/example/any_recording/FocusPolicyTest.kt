package com.example.any_recording

import com.example.any_recording.ui.common.FocusPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusPolicyTest {
    @Test
    fun newEditorFocusesButExistingEditorDoesNot() {
        assertTrue(FocusPolicy.shouldFocusNewEditor(0L))
        assertFalse(FocusPolicy.shouldFocusNewEditor(42L))
    }

    @Test
    fun dialogFocusesPrimaryFieldOnlyOnFirstDisplay() {
        assertTrue(FocusPolicy.shouldFocusDialogField(true, FocusPolicy.DialogField.Primary))
        assertFalse(FocusPolicy.shouldFocusDialogField(false, FocusPolicy.DialogField.Primary))
        assertFalse(FocusPolicy.shouldFocusDialogField(true, FocusPolicy.DialogField.Search))
    }
}
