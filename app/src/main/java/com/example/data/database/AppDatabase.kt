package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.ShiftConfigDao
import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig

class Converters {
    @TypeConverter
    fun fromRef(v: ReferenceType): String = v.name

    @TypeConverter
    fun toRef(s: String?): ReferenceType = try {
        ReferenceType.valueOf(s ?: "WORK")
    } catch (_: Exception) {
        ReferenceType.WORK
    }
}

@Database(entities = [ShiftConfig::class], version = 6, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun shiftConfigDao(): ShiftConfigDao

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
                .addMigrations(MIGRATION_1_3, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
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

        // Limpieza integral: tablas de anotaciones y fechas de pago eliminadas.
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS user_events")
                db.execSQL("DROP TABLE IF EXISTS custom_pay_dates")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shift_config DROP COLUMN showPayDates")
                db.execSQL("ALTER TABLE shift_config DROP COLUMN payDateIndicatorStyle")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shift_config DROP COLUMN workColorArgb")
                db.execSQL("ALTER TABLE shift_config DROP COLUMN freeColorArgb")
            }
        }

        private fun hasColumn(db: SupportSQLiteDatabase, table: String, col: String): Boolean {
            db.query("PRAGMA table_info($table)").use { c ->
                val idx = c.getColumnIndex("name")
                while (c.moveToNext()) if (c.getString(idx) == col) return true
            }
            return false
        }

        private fun addShiftLabels(db: SupportSQLiteDatabase) {
            if (!hasColumn(db, "shift_config", "workLabel")) {
                db.execSQL("ALTER TABLE shift_config ADD COLUMN workLabel TEXT NOT NULL DEFAULT 'Trabajo'")
            }
            if (!hasColumn(db, "shift_config", "freeLabel")) {
                db.execSQL("ALTER TABLE shift_config ADD COLUMN freeLabel TEXT NOT NULL DEFAULT 'Libre'")
            }
        }
    }
}
