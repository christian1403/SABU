package com.example.sabu.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = SabuTeal,
    onPrimary = Color.White,
    primaryContainer = SabuTealContainer,
    onPrimaryContainer = SabuTealDeep,
    secondaryContainer = SabuTealContainer,
    onSecondaryContainer = SabuTealDeep,
    tertiary = SabuApricot,
    background = SabuPaper,
    onBackground = SabuInk,
    surface = SabuPaper,
    onSurface = SabuInk,
    onSurfaceVariant = SabuInkMuted,
    surfaceContainer = SabuSand,
    surfaceContainerHigh = SabuSand,
    surfaceContainerLow = SabuCard,
    outline = SabuOutline,
    error = SabuError,
    errorContainer = SabuErrorContainer,
    onErrorContainer = SabuOnErrorContainer,
)

private val DarkColorScheme = darkColorScheme(
    primary = SabuTealDark,
    onPrimary = SabuTealDeep,
    primaryContainer = SabuTeal,
    onPrimaryContainer = SabuTealContainer,
    tertiary = SabuApricot,
    background = SabuPaperDark,
    surface = SabuPaperDark,
)

/**
 * Tema SABU. Warna dinamis (Material You) sengaja dimatikan supaya
 * tampilan selalu sesuai identitas warna di mockup.
 */
@Composable
fun SABUTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
