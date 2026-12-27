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

/** v2 -> v3: adds tags_table and the note/tag cross-ref table. Only creates tables; notes_table is untouched. */
val MIGRATION_2_3_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `tags_table` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL COLLATE NOCASE)",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_table_name` ON `tags_table` (`name`)",
    "CREATE TABLE IF NOT EXISTS `note_tag_cross_ref` (`noteId` INTEGER NOT NULL, `tagId` INTEGER NOT NULL, PRIMARY KEY(`noteId`, `tagId`), FOREIGN KEY(`noteId`) REFERENCES `notes_table`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`tagId`) REFERENCES `tags_table`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
    "CREATE INDEX IF NOT EXISTS `index_note_tag_cross_ref_tagId` ON `note_tag_cross_ref` (`tagId`)"
)

/** v3 -> v4: adds note_versions and deleted_notes. Only creates tables; existing notes are untouched. */
val MIGRATION_3_4_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `note_versions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `noteId` INTEGER NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `savedAt` INTEGER NOT NULL)",
    "CREATE INDEX IF NOT EXISTS `index_note_versions_noteId` ON `note_versions` (`noteId`)",
    "CREATE TABLE IF NOT EXISTS `deleted_notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `noteId` INTEGER NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `folderId` INTEGER, `tagIds` TEXT NOT NULL, `deletedAt` INTEGER NOT NULL)",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_deleted_notes_noteId` ON `deleted_notes` (`noteId`)"
)
private fun migration(from: Int, to: Int, sql: List<String>) = object : Migration(from, to) {
    override fun migrate(db: SupportSQLiteDatabase) {
        sql.forEach { db.execSQL(it) }
    }
}

val MIGRATION_1_2: Migration = migration(1, 2, MIGRATION_1_2_SQL)

val MIGRATION_2_3: Migration = migration(2, 3, MIGRATION_2_3_SQL)

val MIGRATION_3_4: Migration = migration(3, 4, MIGRATION_3_4_SQL)

val NOTE_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

