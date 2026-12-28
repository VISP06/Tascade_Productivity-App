package com.example.tascade.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun hsv(c: Color): Triple<Float, Float, Float> {
        val mx = maxOf(c.red, c.green, c.blue)
        val d = mx - minOf(c.red, c.green, c.blue)
        val h = when {
            d == 0f -> 0f
            mx == c.red -> 60f * (((c.green - c.blue) / d + 6) % 6)
            mx == c.green -> 60f * ((c.blue - c.red) / d + 2)
            else -> 60f * ((c.red - c.green) / d + 4)
        }
        return Triple(h, if (mx == 0f) 0f else d / mx, mx)
    }

    private fun assertContrast(name: String, fg: Color, bg: Color, min: Double) {
        val c = contrast(fg, bg)
        assertTrue("$name contrast %.2f < $min".format(c), c >= min)
    }

    // ---- mode handling ----

    @Test
    fun resolveDark_followsModeAndSystem() {
        assertEquals(false, resolveDark(ThemeMode.LIGHT, systemDark = true))
        assertEquals(true, resolveDark(ThemeMode.DARK, systemDark = false))
        assertEquals(true, resolveDark(ThemeMode.SYSTEM, systemDark = true))
        assertEquals(false, resolveDark(ThemeMode.SYSTEM, systemDark = false))
    }

    @Test
    fun fromName_defaultsToLight_forMissingOrUnknown() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromName(null))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromName("PURPLE"))
        ThemeMode.values().forEach { assertEquals(it, ThemeMode.fromName(it.name)) }
    }

    // ---- palettes ----

    @Test
    fun lightPalette_isTheOriginalLook() {
        val c = LightTascadeColors
        assertEquals(Color(0xFFFACC15), c.background)
        assertEquals(Color(0xFF1A237E), c.primary)
        assertEquals(Color.White, c.surface)
        assertEquals(Color.Black, c.border)
        assertEquals(Color.Black, c.onSurface)
        assertEquals(Color(0xFFF2C300), c.highlight)
        assertEquals(Color(0xFFFACC15), c.brandYellow)
        assertEquals(Color(0xFF7B1FA2), c.secondary)
    }

    @Test
    fun darkPalette_textIsReadableOnItsBackgrounds() {
        val c = DarkTascadeColors
        listOf(
            "surface" to c.surface, "background" to c.background, "button" to c.button,
            "input" to c.input, "header" to c.header, "bar" to c.bar
        ).forEach { (n, bg) -> assertContrast("onSurface on $n", c.onSurface, bg, 7.0) }
        listOf("surface" to c.surface, "background" to c.background, "button" to c.button).forEach { (n, bg) ->
            assertContrast("muted on $n", c.muted, bg, 4.5)
            assertContrast("secondaryText on $n", c.secondaryText, bg, 4.5)
        }
        assertContrast("accent on surface", c.accent, c.surface, 7.0)
        assertContrast("overdue on surface", c.overdue, c.surface, 4.5)
        assertContrast("overdue on background", c.overdue, c.background, 4.5)
        assertContrast("onPrimary on primary", c.onPrimary, c.primary, 7.0)
        assertContrast("onSelected on selected", c.onSelected, c.selected, 7.0)
        assertContrast("onHighlight on highlight", c.onHighlight, c.highlight, 7.0)
        assertContrast("onTimer on work", c.onTimer, c.timerWork, 7.0)
        assertContrast("onTimer on break", c.onTimer, c.breakSurface, 7.0)
        assertContrast("black on danger", Color.Black, c.danger, 4.5)
        assertContrast("outline on background", c.border, c.background, 7.0)
        assertContrast("shadow on background", c.shadow, c.background, 7.0)
    }

    @Test
    fun darkPalette_usesTheSpecifiedColours() {
        val c = DarkTascadeColors
        val green = Color(0xFFADF032)
        assertEquals(Color(0xFF000000), c.background)
        listOf(c.surface, c.header, c.bar, c.surfaceTint).forEach { assertEquals(Color(0xFF141414), it) }
        listOf(c.button, c.input, c.inputSurface).forEach { assertEquals(Color(0xFF222222), it) }
        listOf(c.primary, c.selected, c.accent, c.highlight, c.checkFill).forEach { assertEquals(green, it) }
        assertEquals(Color.Black, c.onPrimary)
        assertEquals(Color.Black, c.onSelected)
        assertEquals(Color(0xFFF5F5F5), c.onSurface)
        assertEquals(Color(0xFFF5F5F5), c.border)
        assertEquals(Color(0xFFA8A8A8), c.muted)
        assertEquals(Color(0xFFA8A8A8), c.secondaryText)
        assertEquals(Color(0xFFFF5C5C), c.danger)
        assertEquals(Color(0xFFFF5C5C), c.overdue)
        assertEquals(green, c.shadow)
    }

    @Test
    fun darkPalette_timerWorkIsGreen_breakIsWhite() {
        assertEquals(Color(0xFFADF032), DarkTascadeColors.timerWork)
        assertEquals(Color.White, DarkTascadeColors.breakSurface)
    }

    @Test
    fun darkPalette_hasNoYellowNavyOrPurple() {
        val c = DarkTascadeColors
        val all = listOf(
            c.background, c.halftoneDot, c.surface, c.surfaceMuted, c.surfaceTint, c.inputSurface, c.onSurface, c.muted,
            c.border, c.shadow, c.primary, c.onPrimary, c.accent, c.secondary, c.secondaryText, c.checkFill, c.onSecondary,
            c.highlight, c.onHighlight, c.brandYellow, c.danger, c.pause, c.overdue, c.disabled, c.breakSurface,
            c.timerWork, c.onTimer, c.onTimerLabel, c.header, c.onHeader, c.bar, c.onBar, c.selected, c.onSelected,
            c.button, c.input, c.dial, c.onDial
        ) + c.heat
        all.forEach { col ->
            if (col.alpha == 0f) return@forEach
            val (h, s, v) = hsv(col)
            val coloured = s > 0.25f && v > 0.1f
            assertTrue("$col is yellow", !(coloured && h in 35f..65f))
            assertTrue("$col is blue/navy/purple", !(coloured && h in 200f..320f))
        }
    }

    @Test
    fun darkPalette_heatLevelsGetBrighter_andStrongestPops() {
        val heat = DarkTascadeColors.heat
        assertEquals(5, heat.size)
        for (i in 1 until heat.size) assertTrue("heat $i not brighter", heat[i].luminance() > heat[i - 1].luminance())
        assertEquals(DarkTascadeColors.primary, heat.last())
        assertContrast("strongest heat on surface", heat.last(), DarkTascadeColors.surfaceTint, 7.0)
    }

    @Test
    fun staticCardsHaveNoShadowInDark_butLightKeepsItsBlackShadow() {
        assertEquals(Color.Transparent, DarkTascadeColors.softShadow)
        assertEquals(Color.Black, LightTascadeColors.shadow)
        assertEquals(Color.Black, LightTascadeColors.softShadow)
    }
    @Test
    fun lightPalette_coreTextIsReadable() {
        val c = LightTascadeColors
        assertContrast("onSurface on surface", c.onSurface, c.surface, 7.0)
        assertContrast("onPrimary on primary", c.onPrimary, c.primary, 7.0)
        assertContrast("onHighlight on highlight", c.onHighlight, c.highlight, 7.0)
    }

    @Test
    fun bothPalettes_haveFiveHeatLevels_andDistinctSurfaceAndBackground() {
        listOf(LightTascadeColors, DarkTascadeColors).forEach {
            assertEquals(5, it.heat.size)
            assertTrue(it.surface != it.background)
        }
    }
}
