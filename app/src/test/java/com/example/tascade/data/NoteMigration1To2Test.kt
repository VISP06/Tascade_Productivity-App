package com.example.tascade.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteMigration1To2Test {
    @Test
    fun oldNotesSurviveWithSameDataAndNullFolder() {
        val c = SchemaTestUtils.fresh(1)
        c.createStatement().use {
            it.execute("INSERT INTO notes_table (id, title, content, timestamp) VALUES (1, 'First', 'hello', 1000)")
            it.execute("INSERT INTO notes_table (id, title, content, timestamp) VALUES (5, '', 'multi\nline ünï', 2000)")
            it.execute("INSERT INTO notes_table (id, title, content, timestamp) VALUES (7, 'Last', '', 3000)")
        }
        val before = SchemaTestUtils.rows(c, "SELECT id, title, content, timestamp FROM notes_table ORDER BY id")

        SchemaTestUtils.exec(c, MIGRATION_1_2_SQL)

        val after = SchemaTestUtils.rows(c, "SELECT id, title, content, timestamp FROM notes_table ORDER BY id")
        assertEquals(before, after)
        assertEquals(3, after.size)
        assertEquals(listOf(listOf<Any?>(null), listOf(null), listOf(null)), SchemaTestUtils.rows(c, "SELECT folderId FROM notes_table ORDER BY id"))
        assertTrue(SchemaTestUtils.rows(c, "PRAGMA foreign_key_check").isEmpty())
    }

    @Test
    fun migratedStructureEqualsFreshVersion2() {
        val migrated = SchemaTestUtils.fresh(1).also { SchemaTestUtils.exec(it, MIGRATION_1_2_SQL) }
        val fresh = SchemaTestUtils.fresh(2)
        assertEquals(SchemaTestUtils.structure(fresh), SchemaTestUtils.structure(migrated))
    }

    @Test
    fun deletingFolderKeepsNotesAndUnfilesThem() {
        val c = SchemaTestUtils.fresh(1)
        c.createStatement().use { it.execute("INSERT INTO notes_table (id, title, content, timestamp) VALUES (1, 'A', 'x', 1)") }
        SchemaTestUtils.exec(c, MIGRATION_1_2_SQL)
        c.createStatement().use {
            it.execute("INSERT INTO folders_table (id, name) VALUES (1, 'Work')")
            it.execute("UPDATE notes_table SET folderId = 1 WHERE id = 1")
            it.execute("DELETE FROM folders_table WHERE id = 1")
        }
        assertEquals(listOf(listOf<Any?>(1, "A", null)), SchemaTestUtils.rows(c, "SELECT id, title, folderId FROM notes_table"))
    }
}
