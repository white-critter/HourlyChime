package com.hourlychime.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Color(0xFF2D5B7A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD0E4F5),
    onPrimaryContainer = Color(0xFF0A2A40),
    secondary = Color(0xFF52606D),
    surface = Color(0xFFF8FAFC),
    background = Color(0xFFF8FAFC)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9AC9EB),
    onPrimary = Color(0xFF0B2F47),
    primaryContainer = Color(0xFF1B4562),
    onPrimaryContainer = Color(0xFFD0E4F5),
    secondary = Color(0xFFB9C7D4),
    surface = Color(0xFF111418),
    background = Color(0xFF111418)
)

@Composable
fun HourlyChimeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
