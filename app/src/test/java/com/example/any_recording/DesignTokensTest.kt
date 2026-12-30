package com.example.any_recording

import androidx.compose.material3.lightColorScheme
import com.example.any_recording.ui.designsystem.AppDimensions
import com.example.any_recording.ui.designsystem.AppRadii
import com.example.any_recording.ui.designsystem.AppSpacing
import com.example.any_recording.ui.designsystem.appColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class DesignTokensTest {
    @Test
    fun spacingAndTouchTargetsFollowAccessibleBaseline() {
        assertEquals(16f, AppSpacing.pageHorizontal.value, 0f)
        assertEquals(48f, AppDimensions.iconButtonTouchTarget.value, 0f)
        assertEquals(24f, AppRadii.card.value, 0f)
    }

    @Test
    fun semanticColorsExposeDistinctErrorAndSuccessRoles() {
        val colors = appColors(lightColorScheme())
        assertEquals(lightColorScheme().error, colors.error)
        assertNotEquals(colors.success, colors.error)
        assertNotEquals(colors.income, colors.expense)
    }
}
