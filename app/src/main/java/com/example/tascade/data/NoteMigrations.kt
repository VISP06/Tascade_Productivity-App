package com.example.tascade.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migration SQL is kept as plain string lists so JVM unit tests can run the exact same statements.
 * Never use destructive fallback: existing notes must survive every step.
 */

/** v1 -> v2: adds folders_table and notes_table.folderId (nullable FK, ON DELETE SET NULL). SQLite cannot add an FK with ALTER, so notes_table is rebuilt. */
val MIGRATION_1_2_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `folders_table` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)",
    "CREATE TABLE `notes_table_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `folderId` INTEGER, FOREIGN KEY(`folderId`) REFERENCES `folders_table`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
    "INSERT INTO `notes_table_new` (`id`, `title`, `content`, `timestamp`, `folderId`) SELECT `id`, `title`, `content`, `timestamp`, NULL FROM `notes_table`",
    "DROP TABLE `notes_table`",
    "ALTER TABLE `notes_table_new` RENAME TO `notes_table`",
    "CREATE INDEX IF NOT EXISTS `index_notes_table_folderId` ON `notes_table` (`folderId`)"
)

private fun migration(from: Int, to: Int, sql: List<String>) = object : Migration(from, to) {
    override fun migrate(db: SupportSQLiteDatabase) {
        sql.forEach { db.execSQL(it) }
    }
}

val MIGRATION_1_2: Migration = migration(1, 2, MIGRATION_1_2_SQL)

val NOTE_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)
