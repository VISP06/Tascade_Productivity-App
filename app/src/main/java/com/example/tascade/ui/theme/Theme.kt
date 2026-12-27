package com.example.tascade.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DeepBlue = Color(0xFF1A237E)

// One fixed light scheme. The app's neo-brutalist look does not follow system dark mode
// or wallpaper colours, so dialogs and text fields stay readable on every device.
private val TascadeColorScheme = lightColorScheme(
    primary = DeepBlue,
    onPrimary = Color.White,
    secondary = DeepBlue,
    onSecondary = Color.White,
    tertiary = DeepBlue,
    onTertiary = Color.White,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color.White,
    onSurfaceVariant = Color.Black,
    outline = Color.Black
)

@Composable
fun TascadeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TascadeColorScheme,
        typography = Typography,
        content = content
    )
}
