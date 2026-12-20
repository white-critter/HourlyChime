package com.hourlychime.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Nocturne — 밤의 시계 문자판.
 * 달빛 파랑([Accent])은 "누를 수 있음·선택됨", 황동색([Brass])은 "시보가 울리는 정각"만 뜻한다.
 */
object NocturnePalette {
    val Canvas = Color(0xFF0B0E14)
    val Surface = Color(0xFF131822)
    val Subtle = Color(0xFF1B2230)
    val Accent = Color(0xFF89C2FF)
    val AccentSoft = Color(0xFF14263D)
    val Brass = Color(0xFFE2C28E)
    val OnAccent = Color(0xFF061A2E)
    val OnAccentSoft = Color(0xFFD6EAFF)
    val Ink = Color(0xFFEEF1F6)
    val Secondary = Color(0xFF8D96A8)
    val Faint = Color(0xFF596274)
    val Outline = Color(0xFF2A3242)
    val RimBorder = Color(0x12FFFFFF)
    val Error = Color(0xFFFF897D)
    val ErrorContainer = Color(0xFF34181C)
    val OnErrorContainer = Color(0xFFFFB4AB)
    val StatusNormal = Color(0xFF5AE0D2)
    val StatusVibrate = Color(0xFFE8B87D)
    val StatusMuted = Color(0xFFF87171)
}

/** 화면 전체가 공유하는 글자 크기 단계. 숫자는 폭이 고정된 숫자(tnum)를 쓴다. */
object NocturneType {
    private const val TABULAR = "tnum"

    val Title = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    )
    val Section = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    )
    val Body = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.1).sp
    )
    val Label = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium
    )
    val Caption = TextStyle(
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 18.sp
    )
    val Micro = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = TABULAR
    )
    val Value = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = TABULAR
    )
    val Numeric = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = TABULAR
    )
}

private val NocturneColorScheme = darkColorScheme(
    primary = NocturnePalette.Accent,
    onPrimary = NocturnePalette.OnAccent,
    primaryContainer = NocturnePalette.AccentSoft,
    onPrimaryContainer = NocturnePalette.OnAccentSoft,
    secondary = NocturnePalette.Brass,
    onSecondary = Color(0xFF2B1F08),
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
