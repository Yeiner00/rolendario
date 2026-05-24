package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.CustomPayDateDao
import com.example.data.dao.ShiftConfigDao
import com.example.data.dao.UserEventDao
import com.example.data.entity.CustomPayDate
import com.example.data.entity.ShiftConfig
import com.example.data.entity.UserEvent

@Database(entities = [ShiftConfig::class, UserEvent::class, CustomPayDate::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun shiftConfigDao(): ShiftConfigDao
    abstract fun userEventDao(): UserEventDao
    abstract fun customPayDateDao(): CustomPayDateDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "turnosync_database"
                )
                .addMigrations(MIGRATION_1_3, MIGRATION_2_3)
                .build()
                INSTANCE = instance
                instance
            }
        }

        private val MIGRATION_1_3 = object : Migration(1, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addShiftLabels(db)
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addShiftLabels(db)
            }
        }

        private fun addShiftLabels(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE shift_config ADD COLUMN workLabel TEXT NOT NULL DEFAULT 'Trabajo'")
            db.execSQL("ALTER TABLE shift_config ADD COLUMN freeLabel TEXT NOT NULL DEFAULT 'Libre'")
        }
    }
}
