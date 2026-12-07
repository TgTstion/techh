package com.example.techtech.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = NavyLight,
    onPrimary = Color(0xFF0B1E36),
    primaryContainer = NavyDarkContainer,
    onPrimaryContainer = Color.White,
    secondary = Mustard,
    onSecondary = Color(0xFF2B1D00),
    secondaryContainer = Color(0xFF5A4300),
    background = DarkBg,
    surface = DarkSurface
)

private val LightColorScheme = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    primaryContainer = NavyContainer,
    onPrimaryContainer = Color(0xFF0B1E36),
    secondary = Mustard,
    onSecondary = Color(0xFF2B1D00),
    secondaryContainer = MustardContainer,
    onSecondaryContainer = Color(0xFF3A2A00),
    background = Cream,
    surface = Color.White
)

// no dynamic colours, the app should look the same on every phone
@Composable
fun TechtechTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
