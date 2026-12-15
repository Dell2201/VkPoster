package ru.sk48.poster.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1565C0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FF),
    onPrimaryContainer = Color(0xFF0A2E66),
    secondary = Color(0xFF0277BD),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9ECFF),
    onSecondaryContainer = Color(0xFF0B2B42),
    tertiary = Color(0xFF00838F),
    background = Color(0xFFF7F9FC),
    surface = Color(0xFFF7F9FC)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF90BFFF),
    onPrimary = Color(0xFF00306B),
    primaryContainer = Color(0xFF1B4B8F),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFF8ACBFF),
    onSecondary = Color(0xFF00344F),
    tertiary = Color(0xFF7FD6E0)
)

@Composable
fun PosterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
