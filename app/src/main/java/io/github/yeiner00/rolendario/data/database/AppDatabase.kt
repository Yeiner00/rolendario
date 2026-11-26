package io.github.yeiner00.rolendario.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.ShiftChangeCodec
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.dao.ShiftConfigDao
import io.github.yeiner00.rolendario.data.dao.DayNoteDao
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig

class Converters {
    @TypeConverter
    fun fromChanges(changes: List<ShiftChange>): String = ShiftChangeCodec.encode(changes)

    @TypeConverter
    fun toChanges(value: String): List<ShiftChange> = ShiftChangeCodec.decode(value)

    @TypeConverter
    fun fromRef(v: ReferenceType): String = v.name

    @TypeConverter
    fun toRef(s: String?): ReferenceType = ShiftConfigRules.parseReferenceType(s)
}

@Database(entities = [ShiftConfig::class, DayNote::class], version = 8, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun shiftConfigDao(): ShiftConfigDao
    abstract fun dayNoteDao(): DayNoteDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE?.let { return@synchronized it }
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rolendario_database"
                )
                .addMigrations(MIGRATION_1_3, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                .build()
                INSTANCE = instance
                instance
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shift_config ADD COLUMN changes TEXT NOT NULL DEFAULT '[]'")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS day_notes (
                        id TEXT NOT NULL PRIMARY KEY, date TEXT NOT NULL, text TEXT NOT NULL,
                        reminderTime TEXT, reminderToken TEXT, delivered INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_day_notes_date ON day_notes (date)")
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
                // Reconstrucción compatible con el SQLite de todas las API soportadas.
                db.execSQL("""
                    CREATE TABLE shift_config_new (
                        id INTEGER NOT NULL PRIMARY KEY,
                        workDays INTEGER NOT NULL, freeDays INTEGER NOT NULL,
                        referenceDate TEXT NOT NULL, referenceType TEXT NOT NULL,
                        workColorArgb INTEGER NOT NULL, freeColorArgb INTEGER NOT NULL,
                        workLabel TEXT NOT NULL, freeLabel TEXT NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO shift_config_new
                        (id, workDays, freeDays, referenceDate, referenceType, workColorArgb, freeColorArgb, workLabel, freeLabel)
                    SELECT id, workDays, freeDays, referenceDate, referenceType, workColorArgb, freeColorArgb, workLabel, freeLabel
                    FROM shift_config
                """.trimIndent())
                db.execSQL("DROP TABLE shift_config")
                db.execSQL("ALTER TABLE shift_config_new RENAME TO shift_config")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE shift_config_new (
                        id INTEGER NOT NULL PRIMARY KEY,
                        workDays INTEGER NOT NULL, freeDays INTEGER NOT NULL,
                        referenceDate TEXT NOT NULL, referenceType TEXT NOT NULL,
                        workLabel TEXT NOT NULL, freeLabel TEXT NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    INSERT INTO shift_config_new
                        (id, workDays, freeDays, referenceDate, referenceType, workLabel, freeLabel)
                    SELECT id, workDays, freeDays, referenceDate, referenceType, workLabel, freeLabel
                    FROM shift_config
                """.trimIndent())
                db.execSQL("DROP TABLE shift_config")
                db.execSQL("ALTER TABLE shift_config_new RENAME TO shift_config")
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
