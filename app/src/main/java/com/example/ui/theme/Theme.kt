package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GeminiDarkColorScheme = darkColorScheme(
    primary = GeminiPrimaryBlue,
    onPrimary = GeminiBlack,
    primaryContainer = GeminiGlowBlue,
    onPrimaryContainer = GeminiSoftBlue,
    secondary = GeminiPeriwinkle,
    onSecondary = GeminiBlack,
    secondaryContainer = GeminiUserBubble,
    onSecondaryContainer = GeminiTextPrimary,
    tertiary = GeminiSoftBlue,
    onTertiary = GeminiBlack,
    background = GeminiBlack,
    onBackground = GeminiTextPrimary,
    surface = GeminiSurface,
    onSurface = GeminiTextPrimary,
    surfaceVariant = GeminiInputBg,
    onSurfaceVariant = GeminiTextSecondary,
    surfaceContainerLowest = GeminiBlack,
    surfaceContainerLow = GeminiDrawerBg,
    surfaceContainer = GeminiSurface,
    surfaceContainerHigh = GeminiInputBg,
    surfaceContainerHighest = GeminiUserBubble,
    outline = GeminiChipBorder,
    outlineVariant = GeminiDivider,
    error = GeminiErrorRed,
    onError = GeminiBlack,
    errorContainer = GeminiErrorContainer,
    onErrorContainer = GeminiErrorRed
)

private val GeminiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GeminiLiteTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GeminiDarkColorScheme,
        typography = GeminiTypography,
        shapes = GeminiShapes,
        content = content
    )
}
