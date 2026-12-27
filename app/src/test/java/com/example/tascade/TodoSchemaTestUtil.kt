package com.example.tascade

import java.sql.Connection
import java.sql.DriverManager

/** Helpers for running Room migration SQL against a real SQLite database on the JVM. */
object TodoSchemaTestUtil {
    data class Column(val name: String, val type: String, val notNull: Boolean, val default: String?, val pk: Int)

    fun open(): Connection = DriverManager.getConnection("jdbc:sqlite::memory:")

    /** The todo_table CREATE statement from the exported schema JSON of [version]. */
    fun createSql(version: Int): String {
        val path = "/com.example.tascade.data.TodoDatabase/$version.json"
        val json = checkNotNull(javaClass.getResourceAsStream(path)) { "missing $path" }
            .bufferedReader().use { it.readText() }
        val raw = Regex("\"createSql\":\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json)!!.groupValues[1]
        return raw.replace("\\\"", "\"").replace("\\\\", "\\").replace("\${TABLE_NAME}", "todo_table")
    }

    fun columns(conn: Connection): List<Column> =
        conn.createStatement().use { st ->
            st.executeQuery("PRAGMA table_info(todo_table)").use { rs ->
                buildList {
                    while (rs.next()) {
                        add(Column(rs.getString("name"), rs.getString("type"), rs.getInt("notnull") == 1, rs.getString("dflt_value"), rs.getInt("pk")))
                    }
                }
            }
        }

    /** All rows as lists of column values, ordered by id, restricted to [cols]. */
    fun rows(conn: Connection, cols: List<String>): List<List<Any?>> =
        conn.createStatement().use { st ->
            st.executeQuery("SELECT ${cols.joinToString(",")} FROM todo_table ORDER BY id").use { rs ->
                buildList {
                    while (rs.next()) add(cols.indices.map { rs.getObject(it + 1) })
                }
            }
        }

    fun exec(conn: Connection, sql: List<String>) = conn.createStatement().use { st -> sql.forEach { st.execute(it) } }

    /** Asserts that [migrated] has the same table structure as a fresh database built from version [newVersion]. */
    fun freshColumns(newVersion: Int): List<Column> = open().use { fresh ->
        exec(fresh, listOf(createSql(newVersion)))
        columns(fresh)
    }
}
