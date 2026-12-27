package com.example.tascade.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** What the user picked on the profile page. */
enum class ThemeMode {
    LIGHT, DARK, SYSTEM;

    companion object {
        /** Unknown or missing values mean [LIGHT], the app's original look. */
        fun fromName(name: String?): ThemeMode = values().firstOrNull { it.name == name } ?: LIGHT
    }
}

/** The mode the user chose (not the resolved one), so settings screens can show the right option. */
val LocalThemeMode = staticCompositionLocalOf { ThemeMode.LIGHT }

/** True when the dark palette should be used. [systemDark] only matters for [ThemeMode.SYSTEM]. */
fun resolveDark(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> systemDark
}

private fun TascadeColors.toMaterial() =
    if (isDark) {
        darkColorScheme(
            primary = primary, onPrimary = onPrimary,
            secondary = secondary, onSecondary = onSecondary,
            tertiary = highlight, onTertiary = onHighlight,
            background = background, onBackground = onSurface,
            surface = surface, onSurface = onSurface,
            surfaceVariant = surfaceMuted, onSurfaceVariant = onSurface,
            outline = border, error = danger
        )
    } else {
        lightColorScheme(
            primary = primary, onPrimary = onPrimary,
            secondary = secondary, onSecondary = onSecondary,
            tertiary = highlight, onTertiary = onHighlight,
            background = Color.White, onBackground = onSurface,
            surface = surface, onSurface = onSurface,
            surfaceVariant = surface, onSurfaceVariant = onSurface,
            outline = border, error = danger
        )
    }

/** Light, dark, or following the system. The palette is fixed per mode: no wallpaper (dynamic) colours. */
@Composable
fun TascadeTheme(mode: ThemeMode = ThemeMode.LIGHT, content: @Composable () -> Unit) {
    val colors = if (resolveDark(mode, isSystemInDarkTheme())) DarkTascadeColors else LightTascadeColors
    CompositionLocalProvider(LocalThemeMode provides mode) {
        ProvideTascadeColors(colors) {
            MaterialTheme(
                colorScheme = colors.toMaterial(),
                typography = Typography,
                content = content
            )
        }
    }
}
