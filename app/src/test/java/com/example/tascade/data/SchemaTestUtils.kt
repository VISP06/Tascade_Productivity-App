package com.example.tascade.data

import java.sql.Connection
import java.sql.DriverManager

/** Helpers to build and compare SQLite schemas from Room's exported JSON using the JVM sqlite driver. */
object SchemaTestUtils {
    private const val DIR = "/com.example.tascade.data.NoteDatabase"

    /** All createSql statements (tables then their indices, in file order) of exported schema [version]. */
    fun createStatements(version: Int): List<String> {
        val text = javaClass.getResource("$DIR/$version.json")!!.readText()
        val result = mutableListOf<String>()
        var table = ""
        for (line in text.lines()) {
            val t = line.trim()
            Regex("\"tableName\": \"(.*)\",?").matchEntire(t)?.let { table = it.groupValues[1] }
            Regex("\"createSql\": \"(.*)\",?").matchEntire(t)?.let {
                result += it.groupValues[1].replace("\${TABLE_NAME}", table)
            }
        }
        check(result.isNotEmpty()) { "no createSql found for version $version" }
        return result
    }

    fun open(): Connection = DriverManager.getConnection("jdbc:sqlite::memory:").also {
        it.createStatement().use { s -> s.execute("PRAGMA foreign_keys = ON") }
    }

    /** Fresh database built from the exported schema of [version]. */
    fun fresh(version: Int): Connection = open().also { c ->
        c.createStatement().use { s -> createStatements(version).forEach { s.execute(it) } }
    }

    fun exec(c: Connection, sql: List<String>) = c.createStatement().use { s -> sql.forEach { s.execute(it) } }

    fun rows(c: Connection, sql: String): List<List<Any?>> = c.createStatement().use { s ->
        s.executeQuery(sql).use { rs ->
            val n = rs.metaData.columnCount
            buildList { while (rs.next()) add((1..n).map { rs.getObject(it) }) }
        }
    }

    /** Structure of every user table: columns (name, type, notnull, default, pk), indices and foreign keys. */
    fun structure(c: Connection): Map<String, List<String>> {
        val tables = rows(c, "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'room_%'")
            .map { it[0] as String }.sorted()
        return tables.associateWith { t ->
            val cols = rows(c, "PRAGMA table_info(`$t`)").map { "col ${it[1]}|${it[2]}|notnull=${it[3]}|default=${it[4]}|pk=${it[5]}" }
            val idx = rows(c, "PRAGMA index_list(`$t`)")
                .filter { !(it[1] as String).startsWith("sqlite_autoindex") }
                .map { i ->
                    val name = i[1] as String
                    // index_xinfo: seqno, cid, name, desc, coll, key. Key columns only (key = 1).
                    val colsOfIdx = rows(c, "PRAGMA index_xinfo(`$name`)").filter { it[5] == 1 }.joinToString(",") { "${it[2]}/desc=${it[3]}/${it[4]}" }
                    "index $name|unique=${i[2]}|cols=$colsOfIdx"
                }.sorted()
            val fks = rows(c, "PRAGMA foreign_key_list(`$t`)")
                .map { "fk ${it[3]}->${it[2]}.${it[4]}|onUpdate=${it[5]}|onDelete=${it[6]}" }.sorted()
            cols + idx + fks
        }
    }
}

