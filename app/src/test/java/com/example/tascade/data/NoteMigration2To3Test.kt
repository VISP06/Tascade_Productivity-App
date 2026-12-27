package com.example.tascade.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class NoteMigration2To3Test {
    private fun v2WithNotes() = SchemaTestUtils.fresh(2).also { c ->
        c.createStatement().use {
            it.execute("INSERT INTO folders_table (id, name) VALUES (3, 'Work')")
            it.execute("INSERT INTO notes_table (id, title, content, timestamp, folderId) VALUES (1, 'A', 'alpha', 10, 3)")
            it.execute("INSERT INTO notes_table (id, title, content, timestamp, folderId) VALUES (2, 'B', 'b\nünï', 20, NULL)")
        }
    }

    @Test
    fun oldNotesAndFoldersSurviveUnchanged() {
        val c = v2WithNotes()
        val notesBefore = SchemaTestUtils.rows(c, "SELECT * FROM notes_table ORDER BY id")
        val foldersBefore = SchemaTestUtils.rows(c, "SELECT * FROM folders_table ORDER BY id")

        SchemaTestUtils.exec(c, MIGRATION_2_3_SQL)

        assertEquals(2, notesBefore.size)
        assertEquals(notesBefore, SchemaTestUtils.rows(c, "SELECT * FROM notes_table ORDER BY id"))
        assertEquals(foldersBefore, SchemaTestUtils.rows(c, "SELECT * FROM folders_table ORDER BY id"))
        assertTrue(SchemaTestUtils.rows(c, "PRAGMA foreign_key_check").isEmpty())
    }

    @Test
    fun migratedStructureEqualsFreshVersion3() {
        val migrated = v2WithNotes().also { SchemaTestUtils.exec(it, MIGRATION_2_3_SQL) }
        assertEquals(SchemaTestUtils.structure(SchemaTestUtils.fresh(3)), SchemaTestUtils.structure(migrated))
    }

    @Test
    fun chainFromVersion1EqualsFreshVersion3AndKeepsNotes() {
        val c = SchemaTestUtils.fresh(1)
        c.createStatement().use { it.execute("INSERT INTO notes_table (id, title, content, timestamp) VALUES (4, 'Old', 'kept', 99)") }
        SchemaTestUtils.exec(c, MIGRATION_1_2_SQL)
        SchemaTestUtils.exec(c, MIGRATION_2_3_SQL)
        assertEquals(listOf(listOf<Any?>(4, "Old", "kept", 99, null)), SchemaTestUtils.rows(c, "SELECT * FROM notes_table"))
        assertEquals(SchemaTestUtils.structure(SchemaTestUtils.fresh(3)), SchemaTestUtils.structure(c))
    }

    @Test
    fun tagRulesHold() {
        val c = v2WithNotes().also { SchemaTestUtils.exec(it, MIGRATION_2_3_SQL) }
        c.createStatement().use {
            it.execute("INSERT INTO tags_table (id, name) VALUES (1, 'Work')")
            it.execute("INSERT INTO tags_table (id, name) VALUES (2, 'Idea')")
            it.execute("INSERT INTO note_tag_cross_ref VALUES (1, 1), (1, 2), (2, 1)")
        }
        // Case-insensitive uniqueness.
        try {
            c.createStatement().use { it.execute("INSERT INTO tags_table (name) VALUES ('work')") }
            fail("duplicate tag name accepted")
        } catch (e: java.sql.SQLException) { /* expected */ }
        // Deleting a note removes only its links.
        c.createStatement().use { it.execute("DELETE FROM notes_table WHERE id = 1") }
        assertEquals(listOf(listOf<Any?>(2, 1)), SchemaTestUtils.rows(c, "SELECT noteId, tagId FROM note_tag_cross_ref"))
        // Deleting a tag removes its links but keeps the note.
        c.createStatement().use { it.execute("DELETE FROM tags_table WHERE id = 1") }
        assertTrue(SchemaTestUtils.rows(c, "SELECT * FROM note_tag_cross_ref").isEmpty())
        assertEquals(1, SchemaTestUtils.rows(c, "SELECT id FROM notes_table").size)
    }
}
