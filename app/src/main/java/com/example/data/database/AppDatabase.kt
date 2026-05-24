package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.dao.CustomPayDateDao
import com.example.data.dao.ShiftConfigDao
import com.example.data.dao.UserEventDao
import com.example.data.entity.CustomPayDate
import com.example.data.entity.ShiftConfig
import com.example.data.entity.UserEvent

@Database(entities = [ShiftConfig::class, UserEvent::class, CustomPayDate::class], version = 2, exportSchema = false)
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
                .fallbackToDestructiveMigration(true)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
