package com.example.tascade.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.tascade.model.DeletedNote
import com.example.tascade.model.Folder
import com.example.tascade.model.Note
import com.example.tascade.model.NoteTagCrossRef
import com.example.tascade.model.NoteVersion
import com.example.tascade.model.Tag

@Database(entities = [Note::class, Folder::class, Tag::class, NoteTagCrossRef::class, NoteVersion::class, DeletedNote::class], version = 4, exportSchema = true)
abstract class NoteDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao

    companion object {
        @Volatile
        private var Instance: NoteDatabase? = null

        fun getDatabase(context: Context): NoteDatabase {
            return Instance ?: synchronized(this) {
                Room.databaseBuilder(
                    context,
                    NoteDatabase::class.java,
                    "note_database"
                )
                .addMigrations(*NOTE_MIGRATIONS)
                .build()
                .also { Instance = it }
            }
        }
    }
}


