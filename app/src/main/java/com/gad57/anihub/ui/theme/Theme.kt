package com.gad57.anihub.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Золотой цвет для акцентов
val Gold = Color(0xFFFFD700)

private val DarkColorScheme = darkColorScheme(
    primary = Gold,
    secondary = Gold,
    tertiary = Gold,
    background = Color.Black,
    surface = Color(0xFF1A1A1A),
    onBackground = Color.White,
    onSurface = Color.White,
    primaryContainer = Gold.copy(alpha = 0.2f),
    onPrimaryContainer = Gold
)

@Composable
fun AniHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography(),
        content = content
    )
}