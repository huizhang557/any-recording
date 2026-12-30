package com.example.any_recording.ui.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Shared layout rhythm for the application UI. */
object AppSpacing {
    val pageHorizontal: Dp = 16.dp
    val pageHorizontalEnd: Dp = 24.dp
    val pageVertical: Dp = 12.dp
    val section: Dp = 20.dp
    val card: Dp = 16.dp
    val compact: Dp = 8.dp
    val control: Dp = 12.dp
}

/** Shared corner radii for surfaces and controls. */
object AppRadii {
    val card: Dp = 24.dp
    val control: Dp = 20.dp
    val small: Dp = 12.dp
}

/** Shared component dimensions, including accessibility touch targets. */
object AppDimensions {
    val iconButtonTouchTarget: Dp = 48.dp
    val iconSlot: Dp = 24.dp
    val compactIconButtonTouchTarget: Dp = 40.dp
    val sliderHeight: Dp = 32.dp
}

/** Semantic colors derived from the active Material 3 scheme. */
data class AppColors(
    val surface: Color,
    val surfaceMuted: Color,
    val text: Color,
    val textMuted: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val income: Color,
    val expense: Color,
    val reminder: Color,
) {
    companion object {
        fun from(scheme: ColorScheme): AppColors = AppColors(
            surface = scheme.surface,
            surfaceMuted = scheme.surfaceContainerLow,
            text = scheme.onSurface,
            textMuted = scheme.onSurfaceVariant,
            success = Color(0xFF2E7D32),
            warning = Color(0xFF8A6100),
            error = scheme.error,
            income = Color(0xFF2E7D32),
            expense = Color(0xFFBA1A1A),
            reminder = scheme.tertiary,
        )
    }
}

fun appColors(scheme: ColorScheme): AppColors = AppColors.from(scheme)
