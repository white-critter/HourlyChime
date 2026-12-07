package com.hourlychime.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object NocturnePalette {
    val Canvas = Color(0xFF0A0B0E)
    val Surface = Color(0xFF14171D)
    val Subtle = Color(0xFF1E222B)
    val Accent = Color(0xFF89C2FF)
    val AccentSoft = Color(0xFF132A42)
    val AccentSecondary = Color(0xFFA8D4FF)
    val OnAccent = Color(0xFF061A2E)
    val OnAccentSoft = Color(0xFFD6EAFF)
    val Ink = Color(0xFFF3F5F8)
    val Secondary = Color(0xFF8B94A3)
    val Outline = Color(0xFF2A303D)
    val RimBorder = Color(0x14FFFFFF)
    val Error = Color(0xFFFF897D)
    val ErrorContainer = Color(0xFF3B181C)
    val OnErrorContainer = Color(0xFFFFB4AB)
    val StatusNormal = Color(0xFF5AE0D2)
    val StatusVibrate = Color(0xFFE8B87D)
    val StatusMuted = Color(0xFFF87171)
}

private val NocturneColorScheme = darkColorScheme(
    primary = NocturnePalette.Accent,
    onPrimary = NocturnePalette.OnAccent,
    primaryContainer = NocturnePalette.AccentSoft,
    onPrimaryContainer = NocturnePalette.OnAccentSoft,
    secondary = NocturnePalette.AccentSecondary,
    onSecondary = Color(0xFF09223B),
    secondaryContainer = NocturnePalette.Subtle,
    onSecondaryContainer = NocturnePalette.Ink,
    background = NocturnePalette.Canvas,
    onBackground = NocturnePalette.Ink,
    surface = NocturnePalette.Canvas,
    onSurface = NocturnePalette.Ink,
    surfaceVariant = NocturnePalette.Surface,
    onSurfaceVariant = NocturnePalette.Secondary,
    surfaceContainerLow = NocturnePalette.Surface,
    surfaceContainer = NocturnePalette.Surface,
    surfaceContainerHigh = NocturnePalette.Subtle,
    outline = NocturnePalette.Outline,
    outlineVariant = NocturnePalette.RimBorder,
    error = NocturnePalette.Error,
    errorContainer = NocturnePalette.ErrorContainer,
    onErrorContainer = NocturnePalette.OnErrorContainer
)

@Composable
fun HourlyChimeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NocturneColorScheme,
        content = content
    )
}
