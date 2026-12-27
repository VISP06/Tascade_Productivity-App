package com.example.tascade

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TaskTitleTest {
    @Test
    fun trimsSurroundingWhitespace() {
        assertEquals("Buy milk", normalizeTaskTitle("  Buy milk \n"))
    }

    @Test
    fun rejectsBlankInput() {
        assertNull(normalizeTaskTitle(""))
        assertNull(normalizeTaskTitle("   \t\n"))
    }

    @Test
    fun keepsInnerSpaces() {
        assertEquals("a  b", normalizeTaskTitle(" a  b "))
    }
}
