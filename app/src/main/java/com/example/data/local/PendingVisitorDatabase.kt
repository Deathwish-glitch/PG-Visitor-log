package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PendingVisitorEntity::class, PendingResidentMovementEntity::class],
    version = 2,
    exportSchema = false
)
abstract class PendingVisitorDatabase : RoomDatabase() {
    abstract fun pendingVisitorDao(): PendingVisitorDao

    companion object {
        @Volatile
        private var INSTANCE: PendingVisitorDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pending_resident_movements` (
                        `requestId` TEXT NOT NULL,
                        `entryId` TEXT NOT NULL,
                        `studentName` TEXT NOT NULL,
                        `roomNumber` TEXT NOT NULL,
                        `mobileNumber` TEXT NOT NULL,
                        `residentId` TEXT NOT NULL,
                        `purpose` TEXT NOT NULL,
                        `timeOutIst` TEXT NOT NULL,
                        `timeInIst` TEXT NOT NULL,
                        `expectedReturnTime` TEXT NOT NULL,
                        `submissionChannel` TEXT NOT NULL,
                        `recordedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`requestId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): PendingVisitorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PendingVisitorDatabase::class.java,
                    "pg_visitor_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
