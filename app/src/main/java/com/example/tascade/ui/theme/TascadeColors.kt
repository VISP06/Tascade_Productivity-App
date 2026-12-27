package com.example.tascade.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Every colour the app draws with. Screens read these from [TascadeTheme.colors] and never hard-code colours.
 *
 * Neo-brutalist rule in both modes: surfaces have a [border] outline and a hard offset shadow drawn in the
 * same [border] colour. Light mode uses black ink on yellow paper. Dark mode uses warm white ink on near-black.
 */
data class TascadeColors(
    val isDark: Boolean,
    /** Screen background, under the halftone dots. */
    val background: Color,
    val halftoneDot: Color,
    /** Cards, dialogs, inputs. */
    val surface: Color,
    /** Completed cards. */
    val surfaceMuted: Color,
    /** Soft tinted card, for example the heat map. */
    val surfaceTint: Color,
    /** Text field fill in the task dialog. */
    val inputSurface: Color,
    /** Text and icons on [surface] and on [background]. */
    val onSurface: Color,
    /** Hints, captions and placeholders. */
    val muted: Color,
    /** Outlines and the hard offset shadow. */
    val border: Color,
    /** Filled buttons and header bars. */
    val primary: Color,
    val onPrimary: Color,
    /** Primary-coloured text on [surface]. Lighter than [primary] in dark mode so it stays readable. */
    val accent: Color,
    /** Purple bars and chips. */
    val secondary: Color,
    /** Purple text on [surface]. */
    val secondaryText: Color,
    /** Fill of a ticked task checkbox. The tick on it uses [onHighlight]. */
    val checkFill: Color,
    val onSecondary: Color,
    /** Yellow highlights (selected tab, swipe background). Always paired with [onHighlight]. */
    val highlight: Color,
    val onHighlight: Color,
    /** The brand yellow, the same in both modes. Used for labels on [primary] and the time picker dial. */
    val brandYellow: Color,
    /** Destructive buttons. White text goes on it. */
    val danger: Color,
    /** The pause button. White text goes on it. */
    val pause: Color,
    /** Overdue text on [surface]. */
    val overdue: Color,
    val disabled: Color,
    /** Timer card while on a break. */
    val breakSurface: Color,
    /** Heat map squares from no focus (0) to most (4). */
    val heat: List<Color>
)

val LightTascadeColors = TascadeColors(
    isDark = false,
    background = Color(0xFFFACC15),
    halftoneDot = Color.Black.copy(alpha = 0.15f),
    surface = Color.White,
    surfaceMuted = Color.LightGray,
    surfaceTint = Color(0xFFFFFDE7),
    inputSurface = Color.DarkGray,
    onSurface = Color.Black,
    muted = Color.Gray,
    border = Color.Black,
    primary = Color(0xFF1A237E),
    onPrimary = Color.White,
    accent = Color(0xFF1A237E),
    secondary = Color(0xFF7B1FA2),
    secondaryText = Color(0xFF7B1FA2),
    checkFill = Color.Yellow,
    onSecondary = Color.White,
    highlight = Color(0xFFF2C300),
    onHighlight = Color.Black,
    brandYellow = Color(0xFFFACC15),
    danger = Color(0xFFEF4444),
    pause = Color.Red,
    overdue = Color(0xFFDC2626),
    disabled = Color(0xFFB39DDB),
    breakSurface = Color.Cyan,
    heat = listOf(Color.White, Color(0xFFC5CAE9), Color(0xFF7986CB), Color(0xFF3949AB), Color(0xFF1A237E))
)

val DarkTascadeColors = TascadeColors(
    isDark = true,
    background = Color(0xFF14141F),
    halftoneDot = Color.White.copy(alpha = 0.07f),
    surface = Color(0xFF22233A),
    surfaceMuted = Color(0xFF2E3050),
    surfaceTint = Color(0xFF1B1C30),
    inputSurface = Color(0xFF383A5C),
    onSurface = Color(0xFFF4F1E8),
    muted = Color(0xFFB0B3C9),
    border = Color(0xFFEDE8DA),
    primary = Color(0xFF3949AB),
    onPrimary = Color.White,
    accent = Color(0xFFAEB7F0),
    secondary = Color(0xFF8E24AA),
    secondaryText = Color(0xFFCE93D8),
    checkFill = Color(0xFFF2C300),
    onSecondary = Color.White,
    highlight = Color(0xFFF2C300),
    onHighlight = Color.Black,
    brandYellow = Color(0xFFFACC15),
    danger = Color(0xFFD83A3A),
    pause = Color(0xFFD32F2F),
    overdue = Color(0xFFFF8A80),
    disabled = Color(0xFF5C5F82),
    breakSurface = Color(0xFF0D3B46),
    heat = listOf(Color(0xFF22233A), Color(0xFF32407A), Color(0xFF4A5BB5), Color(0xFF7986CB), Color(0xFFC5CAE9))
)

val LocalTascadeColors = staticCompositionLocalOf { LightTascadeColors }

object TascadeTheme {
    val colors: TascadeColors
        @Composable @ReadOnlyComposable get() = LocalTascadeColors.current
}

@Composable
fun ProvideTascadeColors(colors: TascadeColors, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTascadeColors provides colors, content = content)
}
