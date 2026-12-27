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
 * same [border] colour. Light mode uses black ink on yellow paper. Dark mode uses charcoal surfaces with black outlines, light text and yellow as the only accent.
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
    val heat: List<Color>,
    /** Page header bars on the notes and profile screens, and the snackbar. */
    val header: Color,
    val onHeader: Color,
    /** Bottom bar background and its unselected tab content. */
    val bar: Color,
    val onBar: Color,
    /** Selected tab, with its content colour. */
    val selected: Color,
    val onSelected: Color,
    /** Secondary buttons and unselected chips. */
    val button: Color,
    /** Text field fill in dialogs and the note editor. */
    val input: Color,
    /** Time picker dial and unselected time fields, with their text colour. */
    val dial: Color,
    val onDial: Color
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
    heat = listOf(Color.White, Color(0xFFC5CAE9), Color(0xFF7986CB), Color(0xFF3949AB), Color(0xFF1A237E)),
    header = Color(0xFF1A237E),
    onHeader = Color.White,
    bar = Color(0xFFF2C300),
    onBar = Color.Black,
    selected = Color(0xFF7B1FA2),
    onSelected = Color.White,
    button = Color.White,
    input = Color.White,
    dial = Color(0xFFFACC15),
    onDial = Color.Black
)

val DarkTascadeColors = TascadeColors(
    isDark = true,
    background = Color(0xFF242424),
    halftoneDot = Color.White.copy(alpha = 0.05f),
    surface = Color(0xFF333333),
    surfaceMuted = Color(0xFF242424),
    surfaceTint = Color(0xFF333333),
    inputSurface = Color(0xFF444444),
    onSurface = Color(0xFFF5F5F5),
    muted = Color(0xFFB3B3B3),
    border = Color(0xFF000000),
    primary = Color(0xFFFACC15),
    onPrimary = Color(0xFF000000),
    accent = Color(0xFFF5F5F5),
    secondary = Color(0xFF333333),
    secondaryText = Color(0xFFCCCCCC),
    checkFill = Color(0xFFFACC15),
    onSecondary = Color(0xFFF5F5F5),
    highlight = Color(0xFFFACC15),
    onHighlight = Color(0xFF000000),
    brandYellow = Color(0xFFFACC15),
    danger = Color(0xFFFF5252),
    pause = Color(0xFFFF5252),
    overdue = Color(0xFFFF7A7A),
    disabled = Color(0xFF777777),
    breakSurface = Color(0xFF444444),
    heat = listOf(Color(0xFF333333), Color(0xFF65592B), Color(0xFF967F24), Color(0xFFC8A61C), Color(0xFFFACC15)),
    header = Color(0xFF333333),
    onHeader = Color(0xFFF5F5F5),
    bar = Color(0xFF333333),
    onBar = Color(0xFFF5F5F5),
    selected = Color(0xFFFACC15),
    onSelected = Color(0xFF000000),
    button = Color(0xFF444444),
    input = Color(0xFF444444),
    dial = Color(0xFF444444),
    onDial = Color(0xFFF5F5F5)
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
