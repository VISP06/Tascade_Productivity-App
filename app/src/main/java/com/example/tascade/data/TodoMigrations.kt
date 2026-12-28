package com.example.tascade.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Migration SQL as plain strings so JVM unit tests can run exactly what Room runs. */
val TODO_MIGRATION_1_2_SQL = listOf(
    "ALTER TABLE todo_table ADD COLUMN deadline INTEGER"
)

val TODO_MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        TODO_MIGRATION_1_2_SQL.forEach { db.execSQL(it) }
    }
}

val TODO_MIGRATION_2_3_SQL = listOf(
    "ALTER TABLE todo_table ADD COLUMN recurrence TEXT NOT NULL DEFAULT 'NONE'",
    "ALTER TABLE todo_table ADD COLUMN nextCreated INTEGER NOT NULL DEFAULT 0"
)

val TODO_MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        TODO_MIGRATION_2_3_SQL.forEach { db.execSQL(it) }
    }
}

/** Adds the optional description. Existing rows get NULL (no description); nothing is rewritten or dropped. */
val TODO_MIGRATION_3_4_SQL = listOf(
    "ALTER TABLE todo_table ADD COLUMN description TEXT"
)

val TODO_MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        TODO_MIGRATION_3_4_SQL.forEach { db.execSQL(it) }
    }
}
