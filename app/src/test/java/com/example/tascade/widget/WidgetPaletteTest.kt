package com.example.tascade.widget

import com.example.tascade.R
import com.example.tascade.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WidgetPaletteTest {
    @Test
    fun lightMode_usesLightDrawables_evenWhenSystemIsDark() {
        assertEquals(R.drawable.widget_bg, widgetPalette(ThemeMode.LIGHT, systemDark = true).backgroundRes)
    }

    @Test
    fun darkMode_usesDarkDrawables_evenWhenSystemIsLight() {
        val p = widgetPalette(ThemeMode.DARK, systemDark = false)
        assertEquals(R.drawable.widget_bg_dark, p.backgroundRes)
        assertEquals(R.drawable.widget_button_bg_dark, p.buttonRes)
    }

    @Test
    fun systemMode_followsSystem() {
        assertEquals(R.drawable.widget_bg_dark, widgetPalette(ThemeMode.SYSTEM, true).backgroundRes)
        assertEquals(R.drawable.widget_bg, widgetPalette(ThemeMode.SYSTEM, false).backgroundRes)
    }

    @Test
    fun darkTextDiffersFromLightText() {
        assertNotEquals(widgetPalette(ThemeMode.LIGHT, false).textColor, widgetPalette(ThemeMode.DARK, false).textColor)
    }
}
