package com.example.any_recording.ui.theme

import android.graphics.Color.parseColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.any_recording.data.BackgroundColorId

private val hexColorPattern = Regex("^#(?:[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")

/** Returns whether a persisted color ID is a safe custom hexadecimal color. */
fun isValidCustomBackgroundColor(backgroundColorId: String): Boolean = hexColorPattern.matches(backgroundColorId)

/** Maps legacy semantic IDs, color presets, and validated custom HEX values to display colors. */
@Composable
fun recordBackgroundColor(backgroundColorId: String): Color = when (backgroundColorId) {
    BackgroundColorId.PRIMARY -> MaterialTheme.colorScheme.primaryContainer
    BackgroundColorId.SECONDARY -> MaterialTheme.colorScheme.secondaryContainer
    BackgroundColorId.TERTIARY -> MaterialTheme.colorScheme.tertiaryContainer
    BackgroundColorId.PURPLE -> Color(0xFFE9DDFF)
    BackgroundColorId.GREEN -> Color(0xFFD9F2DC)
    BackgroundColorId.YELLOW -> Color(0xFFFFF0BF)
    BackgroundColorId.BLUE -> Color(0xFFD7E8FF)
    else -> backgroundColorId.toComposeColorOrNull() ?: MaterialTheme.colorScheme.surfaceContainerLow
}

/** Chooses a legible icon color for a background swatch. */
fun Color.contrastTint(): Color = if ((red * 0.299f) + (green * 0.587f) + (blue * 0.114f) > 0.55f) Color(0xFF1B1B1F) else Color.White

private fun String.toComposeColorOrNull(): Color? = takeIf(::isValidCustomBackgroundColor)?.let { Color(parseColor(it)) }
