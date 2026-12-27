package com.example.tascade

import com.example.tascade.data.TODO_MIGRATION_1_2_SQL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TodoMigration1To2Test {
    private val oldRows = listOf(
        listOf<Any?>(1, "Buy milk", 0),
        listOf<Any?>(2, "Write report", 1),
        listOf<Any?>(7, "Émoji ✓ title", 0)
    )

    private fun v1WithRows() = TodoSchemaTestUtil.open().also { conn ->
        TodoSchemaTestUtil.exec(conn, listOf(TodoSchemaTestUtil.createSql(1)))
        oldRows.forEach { (id, title, done) ->
            conn.prepareStatement("INSERT INTO todo_table (id, title, isCompleted) VALUES (?, ?, ?)").use {
                it.setObject(1, id); it.setObject(2, title); it.setObject(3, done); it.executeUpdate()
            }
        }
    }

    @Test
    fun oldRowsSurviveWithIdenticalData() {
        v1WithRows().use { conn ->
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_1_2_SQL)
            assertEquals(oldRows, TodoSchemaTestUtil.rows(conn, listOf("id", "title", "isCompleted")))
        }
    }

    @Test
    fun migratedRowsHaveNoDeadline() {
        v1WithRows().use { conn ->
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_1_2_SQL)
            TodoSchemaTestUtil.rows(conn, listOf("deadline")).forEach { assertNull(it[0]) }
        }
    }

    @Test
    fun migratedStructureEqualsFreshVersion2() {
        v1WithRows().use { conn ->
            TodoSchemaTestUtil.exec(conn, TODO_MIGRATION_1_2_SQL)
            assertEquals(TodoSchemaTestUtil.freshColumns(2), TodoSchemaTestUtil.columns(conn))
        }
    }
}
