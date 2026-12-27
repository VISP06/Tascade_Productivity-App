package com.example.tascade.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.Connection

class NoteHistoryTest {
    /** Runs a Room query with :named parameters on JDBC, binding by name in order of appearance. */
    private fun run(c: Connection, sql: String, vararg args: Pair<String, Any?>) {
        val values = args.toMap()
        val names = Regex(":(\\w+)").findAll(sql).map { it.groupValues[1] }.toList()
        c.prepareStatement(Regex(":\\w+").replace(sql, "?")).use { ps ->
            names.forEachIndexed { i, n ->
                require(n in values) { "missing param $n" }
                ps.setObject(i + 1, values[n])
            }
            ps.executeUpdate()
        }
    }

    private fun sql(c: Connection, s: String) = c.createStatement().use { it.execute(s) }

    private fun v3WithNotes() = SchemaTestUtils.fresh(3).also { c ->
        sql(c, "INSERT INTO folders_table (id, name) VALUES (3, 'Work')")
        sql(c, "INSERT INTO notes_table (id, title, content, timestamp, folderId) VALUES (1, 'A', 'alpha', 10, 3)")
        sql(c, "INSERT INTO notes_table (id, title, content, timestamp, folderId) VALUES (2, 'B', 'beta', 20, NULL)")
        sql(c, "INSERT INTO tags_table (id, name) VALUES (1, 'x'), (2, 'y')")
        sql(c, "INSERT INTO note_tag_cross_ref VALUES (1, 1), (1, 2)")
    }

    private fun v4WithNotes() = v3WithNotes().also { SchemaTestUtils.exec(it, MIGRATION_3_4_SQL) }

    // ---- migration ----

    @Test
    fun migration3To4_keepsEveryExistingRow() {
        val c = v3WithNotes()
        val tables = listOf("notes_table", "folders_table", "tags_table", "note_tag_cross_ref")
        val before = tables.associateWith { SchemaTestUtils.rows(c, "SELECT * FROM $it ORDER BY 1, 2") }
        SchemaTestUtils.exec(c, MIGRATION_3_4_SQL)
        tables.forEach { assertEquals(it, before[it], SchemaTestUtils.rows(c, "SELECT * FROM $it ORDER BY 1, 2")) }
        assertTrue(SchemaTestUtils.rows(c, "SELECT * FROM note_versions").isEmpty())
        assertTrue(SchemaTestUtils.rows(c, "SELECT * FROM deleted_notes").isEmpty())
    }

    @Test
    fun migration3To4_structureEqualsFreshVersion4() {
        assertEquals(SchemaTestUtils.structure(SchemaTestUtils.fresh(4)), SchemaTestUtils.structure(v4WithNotes()))
    }

    @Test
    fun chainFromVersion1To4_keepsNoteAndMatchesFreshVersion4() {
        val c = SchemaTestUtils.fresh(1)
        sql(c, "INSERT INTO notes_table (id, title, content, timestamp) VALUES (4, 'Old', 'kept', 99)")
        SchemaTestUtils.exec(c, MIGRATION_1_2_SQL)
        SchemaTestUtils.exec(c, MIGRATION_2_3_SQL)
        SchemaTestUtils.exec(c, MIGRATION_3_4_SQL)
        assertEquals(listOf(listOf<Any?>(4, "Old", "kept", 99, null)), SchemaTestUtils.rows(c, "SELECT * FROM notes_table"))
        assertEquals(SchemaTestUtils.structure(SchemaTestUtils.fresh(4)), SchemaTestUtils.structure(c))
    }

    // ---- versions ----

    private fun overwrite(c: Connection, id: Int, title: String, content: String, now: Long) {
        // Same order as NoteDao.updateNoteWithHistory.
        run(c, ARCHIVE_VERSION_SQL, "now" to now, "id" to id, "newTitle" to title, "newContent" to content)
        run(c, PRUNE_VERSIONS_SQL, "noteId" to id)
        sql(c, "UPDATE notes_table SET title='${title}', content='${content}', timestamp=$now WHERE id=$id")
    }

    private fun versions(c: Connection, id: Int) =
        SchemaTestUtils.rows(c, "SELECT content FROM note_versions WHERE noteId=$id ORDER BY id").map { it[0] }

    @Test
    fun overwriteKeepsPreviousText() {
        val c = v4WithNotes()
        overwrite(c, 2, "B", "beta two", 100)
        assertEquals(listOf<Any?>("beta"), versions(c, 2))
        assertEquals(listOf(listOf<Any?>(2, "B", "beta", 20, 100)),
            SchemaTestUtils.rows(c, "SELECT noteId, title, content, timestamp, savedAt FROM note_versions"))
    }

    @Test
    fun saveWithoutTextChangeCreatesNoVersion() {
        val c = v4WithNotes()
        overwrite(c, 2, "B", "beta", 100)
        assertTrue(versions(c, 2).isEmpty())
    }

    @Test
    fun keepsOnlyLast20VersionsPerNote_andLeavesOtherNotesAlone() {
        val c = v4WithNotes()
        overwrite(c, 1, "A", "a-1", 50)
        for (i in 1..25) overwrite(c, 2, "B", "v$i", 100L + i)
        val kept = versions(c, 2)
        assertEquals(20, kept.size)
        // 26 states existed before the last overwrite: beta, v1..v24 were archived (25 versions), oldest 5 pruned.
        assertEquals("v5", kept.first())
        assertEquals("v24", kept.last())
        assertEquals(listOf<Any?>("alpha"), versions(c, 1))
    }

    @Test
    fun restoringAVersionKeepsTheCurrentTextInHistory() {
        val c = v4WithNotes()
        overwrite(c, 2, "B", "second", 100)          // history: beta
        overwrite(c, 2, "B", "third", 200)           // history: beta, second
        val firstId = (SchemaTestUtils.rows(c, "SELECT id FROM note_versions WHERE content='beta'")[0][0] as Int)
        // restoreVersion = overwrite the note with the version's text, archiving the current text first.
        overwrite(c, 2, "B", "beta", 300)
        assertEquals(listOf<Any?>("beta", "second", "third"), versions(c, 2))
        assertEquals("beta", SchemaTestUtils.rows(c, "SELECT content FROM notes_table WHERE id=2")[0][0])
        assertTrue(firstId > 0)
    }

    // ---- deleted notes ----

    @Test
    fun deletedNoteKeepsTagsAndCanBeRestored() {
        val c = v4WithNotes()
        run(c, ARCHIVE_DELETED_SQL, "now" to 500L, "id" to 1)
        sql(c, "DELETE FROM notes_table WHERE id = 1")
        assertEquals(1, SchemaTestUtils.rows(c, "SELECT * FROM deleted_notes").size)
        assertTrue(SchemaTestUtils.rows(c, "SELECT * FROM note_tag_cross_ref").isEmpty())

        val tagCsv = SchemaTestUtils.rows(c, "SELECT tagIds FROM deleted_notes WHERE noteId = 1")[0][0] as String
        assertEquals(setOf(1, 2), tagCsv.split(',').map { it.toInt() }.toSet())

        run(c, RESTORE_DELETED_SQL, "noteId" to 1)
        assertEquals(listOf(listOf<Any?>(1, "A", "alpha", 10, 3)), SchemaTestUtils.rows(c, "SELECT * FROM notes_table WHERE id = 1"))
    }

    @Test
    fun restoreUsesNullFolderWhenFolderWasDeletedMeanwhile() {
        val c = v4WithNotes()
        run(c, ARCHIVE_DELETED_SQL, "now" to 500L, "id" to 1)
        sql(c, "DELETE FROM notes_table WHERE id = 1")
        sql(c, "DELETE FROM folders_table WHERE id = 3")
        run(c, RESTORE_DELETED_SQL, "noteId" to 1)
        assertEquals(listOf<Any?>(null), SchemaTestUtils.rows(c, "SELECT folderId FROM notes_table WHERE id = 1").map { it[0] })
        assertTrue(SchemaTestUtils.rows(c, "PRAGMA foreign_key_check").isEmpty())
    }

    @Test
    fun restoreNeverOverwritesALiveNote() {
        val c = v4WithNotes()
        run(c, ARCHIVE_DELETED_SQL, "now" to 500L, "id" to 2)
        sql(c, "UPDATE notes_table SET content = 'edited since' WHERE id = 2")
        run(c, RESTORE_DELETED_SQL, "noteId" to 2)
        assertEquals("edited since", SchemaTestUtils.rows(c, "SELECT content FROM notes_table WHERE id = 2")[0][0])
    }

    @Test
    fun deletingAgainAfterRestoreReplacesTheRecoveryRow() {
        val c = v4WithNotes()
        run(c, ARCHIVE_DELETED_SQL, "now" to 500L, "id" to 2)
        run(c, ARCHIVE_DELETED_SQL, "now" to 900L, "id" to 2)
        assertEquals(listOf<Any?>(900), SchemaTestUtils.rows(c, "SELECT deletedAt FROM deleted_notes").map { it[0] })
    }

    // ---- purge ----

    @Test
    fun purgeRemovesOnlyExpiredDeletedNotesAndUnreachableVersions() {
        val c = v4WithNotes()
        val now = 100L * DELETED_NOTE_RETENTION_MS
        // Note 1 deleted 31 days ago, note 2 deleted 29 days ago, both with history. Note 5 is gone for good.
        sql(c, "INSERT INTO deleted_notes (noteId, title, content, timestamp, folderId, tagIds, deletedAt) VALUES (1,'A','alpha',10,NULL,'',${now - 31L * 86_400_000})")
        sql(c, "INSERT INTO deleted_notes (noteId, title, content, timestamp, folderId, tagIds, deletedAt) VALUES (2,'B','beta',20,NULL,'',${now - 29L * 86_400_000})")
        sql(c, "DELETE FROM notes_table")
        sql(c, "INSERT INTO notes_table (id, title, content, timestamp) VALUES (9, 'Live', 'live', 1)")
        for (id in listOf(1, 2, 5, 9)) sql(c, "INSERT INTO note_versions (noteId, title, content, timestamp, savedAt) VALUES ($id, 't', 'old', 1, 2)")

        run(c, PURGE_DELETED_SQL, "cutoff" to now - DELETED_NOTE_RETENTION_MS)
        run(c, PURGE_ORPHAN_VERSIONS_SQL)

        assertEquals(listOf<Any?>(2), SchemaTestUtils.rows(c, "SELECT noteId FROM deleted_notes").map { it[0] })
        assertEquals(listOf<Any?>(2, 9), SchemaTestUtils.rows(c, "SELECT noteId FROM note_versions ORDER BY noteId").map { it[0] })
    }
}
