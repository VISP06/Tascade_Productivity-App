package com.example.tascade.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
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
            "surface" to c.surface, "background" to c.background, "surfaceMuted" to c.surfaceMuted,
            "surfaceTint" to c.surfaceTint, "inputSurface" to c.inputSurface, "breakSurface" to c.breakSurface
        ).forEach { (n, bg) -> assertContrast("onSurface on $n", c.onSurface, bg, 4.5) }
        listOf("surface" to c.surface, "background" to c.background, "surfaceMuted" to c.surfaceMuted).forEach { (n, bg) ->
            assertContrast("muted on $n", c.muted, bg, 4.5)
        }
        assertContrast("accent on surface", c.accent, c.surface, 4.5)
        assertContrast("secondaryText on surface", c.secondaryText, c.surface, 4.5)
        assertContrast("overdue on surface", c.overdue, c.surface, 4.5)
        assertContrast("onPrimary on primary", c.onPrimary, c.primary, 4.5)
        assertContrast("onSecondary on secondary", c.onSecondary, c.secondary, 4.5)
        assertContrast("onHeader on header", c.onHeader, c.header, 4.5)
        assertContrast("onBar on bar", c.onBar, c.bar, 4.5)
        assertContrast("onSelected on selected", c.onSelected, c.selected, 4.5)
        assertContrast("onSurface on button", c.onSurface, c.button, 4.5)
        assertContrast("onDial on dial", c.onDial, c.dial, 4.5)
        assertContrast("onHighlight on highlight", c.onHighlight, c.highlight, 4.5)
        assertContrast("black on danger", Color.Black, c.danger, 4.5)
        assertContrast("black on pause", Color.Black, c.pause, 4.5)
        assertContrast("onHighlight on checkFill", c.onHighlight, c.checkFill, 4.5)
        assertContrast("onHighlight on brandYellow", c.onHighlight, c.brandYellow, 4.5)
    }

    @Test
    fun darkPalette_usesTheSpecifiedCharcoalShadesAndYellowAccent() {
        val c = DarkTascadeColors
        assertEquals(Color(0xFF242424), c.background)
        listOf(c.surface, c.header, c.bar, c.secondary, c.surfaceTint).forEach { assertEquals(Color(0xFF333333), it) }
        listOf(c.button, c.input, c.inputSurface).forEach { assertEquals(Color(0xFF444444), it) }
        assertEquals(Color.Black, c.border)
        assertEquals(Color(0xFFF5F5F5), c.onSurface)
        listOf(c.primary, c.selected, c.highlight, c.brandYellow).forEach { assertEquals(Color(0xFFFACC15), it) }
        assertEquals(Color.Black, c.onPrimary)
        assertEquals(Color.Black, c.onSelected)
        assertEquals(Color(0xFF333333), c.heat.first())
        assertEquals(Color(0xFFFACC15), c.heat.last())
    }

    @Test
    fun darkPalette_heatLevelsGetBrighter_andStrongestPops() {
        val heat = DarkTascadeColors.heat
        assertEquals(5, heat.size)
        for (i in 1 until heat.size) assertTrue("heat $i not brighter", heat[i].luminance() > heat[i - 1].luminance())
        assertContrast("strongest heat on surfaceTint", heat.last(), DarkTascadeColors.surfaceTint, 3.0)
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
