package com.example.tascade

import com.example.tascade.data.CLAIM_NEXT_OCCURRENCE_SQL
import com.example.tascade.data.TODO_MIGRATION_1_2_SQL
import com.example.tascade.data.TODO_MIGRATION_2_3_SQL
import org.junit.Assert.assertEquals
import org.junit.Test

class TodoMigration2To3Test {
    private val oldRows = listOf(
        listOf<Any?>(1, "Buy milk", 0, null),
        listOf<Any?>(2, "Write report", 1, 1709596800000L),
        listOf<Any?>(9, "Call mom", 0, 1712000000000L)
    )
    private val oldCols = listOf("id", "title", "isCompleted", "deadline")

    private fun v2WithRows() = TodoSchemaTestUtil.open().also { conn ->
        TodoSchemaTestUtil.exec(conn, listOf(TodoSchemaTestUtil.createSql(2)))
        oldRows.forEach { row ->
            conn.prepareStatement("INSERT INTO todo_table (id, title, isCompleted, deadline) VALUES (?, ?, ?, ?)").use {
                row.forEachIndexed { i, v -> it.setObject(i + 1, v) }
                it.executeUpdate()
            }
        }
    }

    private fun normalise(rows: List<List<Any?>>) = rows.map { r -> r.map { (it as? Number)?.toLong() ?: it } }

    @Test
    fun oldRowsSurviveWithIdenticalData() {
        v2WithRows().use { conn ->
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_2_3_SQL)
            assertEquals(normalise(oldRows), normalise(TodoSchemaTestUtil.rows(conn, oldCols)))
        }
    }

    @Test
    fun migratedRowsDoNotRepeat() {
        v2WithRows().use { conn ->
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_2_3_SQL)
            TodoSchemaTestUtil.rows(conn, listOf("recurrence", "nextCreated")).forEach {
                assertEquals(listOf<Any?>("NONE", 0), it)
            }
        }
    }

    @Test
    fun migratedStructureEqualsFreshVersion3() {
        v2WithRows().use { conn ->
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_2_3_SQL)
            assertEquals(TodoSchemaTestUtil.freshColumns(3), TodoSchemaTestUtil.columns(conn))
        }
    }

    @Test
    fun chainedMigrationFrom1Reaches3() {
        TodoSchemaTestUtil.open().use { conn ->
            TodoSchemaTestUtil.exec(conn, listOf(TodoSchemaTestUtil.createSql(1),
                "INSERT INTO todo_table (id, title, isCompleted) VALUES (4, 'Old task', 1)"))
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_1_2_SQL + TODO_MIGRATION_2_3_SQL)
            assertEquals(TodoSchemaTestUtil.freshColumns(3), TodoSchemaTestUtil.columns(conn))
            assertEquals(listOf(listOf<Any?>(4, "Old task", 1, null, "NONE", 0)),
                TodoSchemaTestUtil.rows(conn, listOf("id", "title", "isCompleted", "deadline", "recurrence", "nextCreated")))
        }
    }

    /** The guard used by TodoDao.completeTask: only the first claim on a recurring task succeeds. */
    @Test
    fun claimNextOccurrenceSucceedsOnlyOnce() {
        TodoSchemaTestUtil.open().use { conn ->
            TodoSchemaTestUtil.exec(conn, listOf(TodoSchemaTestUtil.createSql(3),
                "INSERT INTO todo_table (id, title, isCompleted, recurrence) VALUES (1, 'Daily', 0, 'DAILY')",
                "INSERT INTO todo_table (id, title, isCompleted) VALUES (2, 'Once', 0)"))
            val sql = CLAIM_NEXT_OCCURRENCE_SQL.replace(":id", "?")
            fun claim(id: Int) = conn.prepareStatement(sql).use { it.setInt(1, id); it.executeUpdate() }
            assertEquals(1, claim(1))
            // Un-check and re-check, double tap or a repeated update: no second claim.
            TodoSchemaTestUtil.exec(conn, listOf("UPDATE todo_table SET isCompleted = 0 WHERE id = 1"))
            assertEquals(0, claim(1))
            assertEquals(0, claim(1))
            // A non-recurring task never claims.
            assertEquals(0, claim(2))
        }
    }
}
