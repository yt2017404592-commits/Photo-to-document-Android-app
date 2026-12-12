package com.photodocpro.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = Color(0xFF475569),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF0F172A),
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF451A03),
    background = Color(0xFFF7FAF9),
    onBackground = Color(0xFF14201F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14201F),
    surfaceVariant = Color(0xFFE6EEEC),
    onSurfaceVariant = Color(0xFF405351),
    outline = Color(0xFF7A8D8A),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5EEAD4),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF0F5F58),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFFB6C2D1),
    onSecondary = Color(0xFF1E293B),
    secondaryContainer = Color(0xFF334155),
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFFFCD34D),
    onTertiary = Color(0xFF3B2300),
    tertiaryContainer = Color(0xFF5B3A00),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF101414),
    onBackground = Color(0xFFE1E8E6),
    surface = Color(0xFF171D1C),
    onSurface = Color(0xFFE1E8E6),
    surfaceVariant = Color(0xFF2B3533),
    onSurfaceVariant = Color(0xFFB4C4C1),
    outline = Color(0xFF7F918E),
    error = Color(0xFFF2B8B5),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

@Composable
fun PhotoDocTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content
    )
}
