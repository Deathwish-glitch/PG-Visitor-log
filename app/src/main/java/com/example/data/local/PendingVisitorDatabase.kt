package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [PendingVisitorEntity::class], version = 1, exportSchema = false)
abstract class PendingVisitorDatabase : RoomDatabase() {
    abstract fun pendingVisitorDao(): PendingVisitorDao

    companion object {
        @Volatile
        private var INSTANCE: PendingVisitorDatabase? = null

        fun getInstance(context: Context): PendingVisitorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PendingVisitorDatabase::class.java,
                    "pg_visitor_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
