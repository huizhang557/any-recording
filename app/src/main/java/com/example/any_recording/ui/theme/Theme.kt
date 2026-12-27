package com.example.any_recording.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val EyeComfortWarmColor = Color(0xFFFFF3D6)

@Composable
fun AnyrecordingTheme(
    appBackgroundColor: String = "#FFFFFBFE",
    eyeComfortEnabled: Boolean = false,
    eyeComfortStrength: Float = 0.35f,
    content: @Composable () -> Unit
) {
    val configuredBackground = runCatching {
        Color(android.graphics.Color.parseColor(appBackgroundColor))
    }.getOrDefault(LightBackground)
    val background = applyEyeComfort(
        color = configuredBackground,
        enabled = eyeComfortEnabled,
        strength = eyeComfortStrength
    )
    val darkBackground = background.relativeLuminance() < 0.45f
    val contentColor = if (darkBackground) Color(0xFFF7F4FA) else Color(0xFF1D1B20)
    val baseSurface = if (darkBackground) background.blendWith(Color.White, 0.10f) else background.blendWith(Color.Black, 0.035f)
    val baseElevatedSurface = if (darkBackground) background.blendWith(Color.White, 0.16f) else background.blendWith(Color.Black, 0.065f)
    val surface = applyEyeComfort(baseSurface, eyeComfortEnabled, eyeComfortStrength)
    val elevatedSurface = applyEyeComfort(baseElevatedSurface, eyeComfortEnabled, eyeComfortStrength)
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

/** Mixes theme surfaces toward a warm baseline without changing custom record card colors. */
fun applyEyeComfort(color: Color, enabled: Boolean, strength: Float): Color =
    if (enabled) color.blendWith(EyeComfortWarmColor, strength.coerceIn(0f, 1f)) else color

private fun Color.relativeLuminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

private fun Color.blendWith(other: Color, amount: Float): Color = Color(
    red = red + (other.red - red) * amount,
    green = green + (other.green - green) * amount,
    blue = blue + (other.blue - blue) * amount,
    alpha = 1f
)
