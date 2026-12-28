package com.example.tascade

import com.example.tascade.data.TODO_MIGRATION_1_2_SQL
import com.example.tascade.data.TODO_MIGRATION_2_3_SQL
import com.example.tascade.data.TODO_MIGRATION_3_4_SQL
import org.junit.Assert.assertEquals
import org.junit.Test

class TodoMigration3To4Test {
    private val cols = listOf("id", "title", "isCompleted", "deadline", "recurrence", "nextCreated")
    private val oldRows = listOf(
        listOf<Any?>(1, "Buy milk", 0, null, "NONE", 0),
        listOf<Any?>(2, "Write report", 1, 1709596800000L, "WEEKLY", 1),
        listOf<Any?>(9, "Call mom", 0, 1712000000000L, "DAILY", 0)
    )

    private fun v3WithRows() = TodoSchemaTestUtil.open().also { conn ->
        TodoSchemaTestUtil.exec(conn, listOf(TodoSchemaTestUtil.createSql(3)))
        oldRows.forEach { row ->
            conn.prepareStatement("INSERT INTO todo_table (id, title, isCompleted, deadline, recurrence, nextCreated) VALUES (?, ?, ?, ?, ?, ?)").use {
                row.forEachIndexed { i, v -> it.setObject(i + 1, v) }
                it.executeUpdate()
            }
        }
    }

    private fun normalise(rows: List<List<Any?>>) = rows.map { r -> r.map { (it as? Number)?.toLong() ?: it } }

    @Test fun oldRowsSurviveWithIdenticalData() {
        v3WithRows().use { conn ->
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_3_4_SQL)
            assertEquals(normalise(oldRows), normalise(TodoSchemaTestUtil.rows(conn, cols)))
        }
    }

    @Test fun existingTasksGetNoDescription() {
        v3WithRows().use { conn ->
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_3_4_SQL)
            TodoSchemaTestUtil.rows(conn, listOf("description")).forEach { assertEquals(listOf<Any?>(null), it) }
        }
    }

    @Test fun rowCountIsUnchanged() {
        v3WithRows().use { conn ->
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_3_4_SQL)
            assertEquals(oldRows.size, TodoSchemaTestUtil.rows(conn, listOf("id")).size)
        }
    }

    @Test fun migratedStructureEqualsFreshVersion4() {
        v3WithRows().use { conn ->
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_3_4_SQL)
            assertEquals(TodoSchemaTestUtil.freshColumns(4), TodoSchemaTestUtil.columns(conn))
        }
    }

    @Test fun newColumnStoresText() {
        v3WithRows().use { conn ->
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_3_4_SQL + "UPDATE todo_table SET description = 'two litres' WHERE id = 1")
            assertEquals(listOf<List<Any?>>(listOf("two litres")), TodoSchemaTestUtil.rows(conn, listOf("description")).take(1))
        }
    }

    @Test fun chainedMigrationFrom1Reaches4() {
        TodoSchemaTestUtil.open().use { conn ->
            TodoSchemaTestUtil.exec(conn, listOf(TodoSchemaTestUtil.createSql(1),
                "INSERT INTO todo_table (id, title, isCompleted) VALUES (4, 'Old task', 1)"))
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_1_2_SQL + TODO_MIGRATION_2_3_SQL + TODO_MIGRATION_3_4_SQL)
            assertEquals(TodoSchemaTestUtil.freshColumns(4), TodoSchemaTestUtil.columns(conn))
            assertEquals(listOf(listOf<Any?>(4, "Old task", 1, null, "NONE", 0, null)),
                TodoSchemaTestUtil.rows(conn, cols + "description"))
        }
    }

    @Test fun runningTheMigrationTwiceIsRejectedNotSilentlyApplied() {
        v3WithRows().use { conn ->
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_3_4_SQL)
            val failed = try { TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_3_4_SQL); false } catch (e: java.sql.SQLException) { true }
            assertEquals(true, failed)
            assertEquals(normalise(oldRows), normalise(TodoSchemaTestUtil.rows(conn, cols)))
        }
    }
}
