package com.example.tascade.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.tascade.model.FocusSession

// Version 1 has no migration. Any later schema change needs an explicit, tested Migration.
@Database(entities = [FocusSession::class], version = 1, exportSchema = true)
abstract class SessionDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao

    companion object {
        @Volatile
        private var Instance: SessionDatabase? = null

        fun getDatabase(context: Context): SessionDatabase {
            return Instance ?: synchronized(this) {
                Room
                    .databaseBuilder(context.applicationContext, SessionDatabase::class.java, "session_database")
                    .build()
                    .also { Instance = it }
            }
        }
    }
}