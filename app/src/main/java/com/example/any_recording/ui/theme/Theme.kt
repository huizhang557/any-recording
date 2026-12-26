package com.example.any_recording.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun AnyrecordingTheme(appBackgroundColor: String = "#FFFFFBFE", content: @Composable () -> Unit) {
    val background = runCatching {
        Color(android.graphics.Color.parseColor(appBackgroundColor))
    }.getOrDefault(LightBackground)
    val darkBackground = (0.2126f * background.red + 0.7152f * background.green + 0.0722f * background.blue) < 0.45f
    val contentColor = if (darkBackground) Color(0xFFF7F4FA) else Color(0xFF1D1B20)
    val surface = if (darkBackground) background.blendWith(Color.White, 0.10f) else background.blendWith(Color.Black, 0.035f)
    val elevatedSurface = if (darkBackground) background.blendWith(Color.White, 0.16f) else background.blendWith(Color.Black, 0.065f)
    val colorScheme = lightColorScheme(
        primary = Purple40,
        secondary = PurpleGrey40,
        tertiary = Pink40,
        background = background,
        surface = background,
        surfaceVariant = surface,
        surfaceContainerLowest = background,
        surfaceContainerLow = surface,
        surfaceContainer = elevatedSurface,
        surfaceContainerHigh = elevatedSurface.blendWith(if (darkBackground) Color.White else Color.Black, 0.04f),
        onSurface = contentColor,
        onSurfaceVariant = if (darkBackground) contentColor.copy(alpha = 0.78f) else Color(0xFF49454F),
        onBackground = contentColor
    )
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}

private fun Color.blendWith(other: Color, amount: Float): Color = Color(
    red = red + (other.red - red) * amount,
    green = green + (other.green - green) * amount,
    blue = blue + (other.blue - blue) * amount,
    alpha = 1f
)
