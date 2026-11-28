package com.minimal.pdfreader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    surface = DarkSurface,
    onSurface = PureWhite,
    background = PureBlack,
    onBackground = PureWhite
)

private val LightColorScheme = lightColorScheme(
    primary = PureBlack,
    onPrimary = PureWhite,
    surface = PureWhite,
    onSurface = PureBlack,
    background = PureWhite,
    onBackground = PureBlack
)

@Composable
fun MinimalPdfTheme(
    darkTheme: Boolean = true, // Default to sleek dark theme
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
