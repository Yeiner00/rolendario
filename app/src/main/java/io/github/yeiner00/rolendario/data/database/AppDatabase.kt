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
import io.github.yeiner00.rolendario.data.entity.GuardShift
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

@Database(entities = [ShiftConfig::class, DayNote::class], version = 4, exportSchema = true)
@TypeConverters(Converters::class)
// v2: recordatorios anuales. v3: guardias de oficial. v4: horario de cada guardia. Cada cambio futuro de entidades debe subir la versión y
// añadir una Migration probada: los datos de los usuarios no se descartan.
abstract class AppDatabase : RoomDatabase() {
    abstract fun shiftConfigDao(): ShiftConfigDao
    abstract fun dayNoteDao(): DayNoteDao

    companion object {
        /** Agrega la repetición anual sin tocar los apuntes existentes. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE day_notes ADD COLUMN repeatYearly INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE day_notes ADD COLUMN deliveredOccurrence TEXT")
            }
        }

        /** Agrega la guardia de oficial; los apuntes existentes quedan como notas. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE day_notes ADD COLUMN guard TEXT")
            }
        }

        /** Cada guardia guarda su horario; las existentes toman el que tenían hasta ahora. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE day_notes ADD COLUMN guardHours TEXT")
                GuardShift.entries.forEach {
                    db.execSQL("UPDATE day_notes SET guardHours = ? WHERE guard = ?", arrayOf(it.hours, it.name))
                }
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE?.let { return@synchronized it }
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rolendario_database"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
