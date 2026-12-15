package io.github.yeiner00.rolendario.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.yeiner00.rolendario.data.AppPrefs
import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.ShiftChangeCodec
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.dao.ShiftConfigDao
import io.github.yeiner00.rolendario.data.dao.DayNoteDao
import io.github.yeiner00.rolendario.data.dao.MarkDao
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern

class Converters {
    @TypeConverter
    fun fromChanges(changes: List<ShiftChange>): String = ShiftChangeCodec.encode(changes)

    @TypeConverter
    fun toChanges(value: String): List<ShiftChange> = ShiftChangeCodec.decode(value)

    @TypeConverter
    fun fromPattern(pattern: ShiftPattern): String = ShiftChangeCodec.encodePattern(pattern)

    @TypeConverter
    fun toPattern(value: String): ShiftPattern = ShiftChangeCodec.decodePattern(value)
}

@Database(entities = [ShiftConfig::class, DayNote::class, Mark::class], version = 7, exportSchema = true)
@TypeConverters(Converters::class)
// v2: recordatorios anuales. v3: guardias de oficial. v4: horario de cada guardia. v5: roles por tramos.
// v6: catálogo de marcas. Cada cambio futuro de entidades debe subir la versión y
// añadir una Migration probada: los datos de los usuarios no se descartan.
abstract class AppDatabase : RoomDatabase() {
    abstract fun shiftConfigDao(): ShiftConfigDao
    abstract fun dayNoteDao(): DayNoteDao
    abstract fun markDao(): MarkDao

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

        /**
         * El rol pasa de "N de trabajo + M libres" a un ciclo de tramos. Cada rol, el original y cada
         * cambio del historial, queda como [Trabajo ×N, Libre ×M] con la misma ancla: el calendario
         * no cambia. Las etiquetas siguen siendo las compartidas de trabajo y libres.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `shift_config_new` (`id` INTEGER NOT NULL, " +
                    "`base` TEXT NOT NULL, `workLabel` TEXT NOT NULL, `freeLabel` TEXT NOT NULL, " +
                    "`changes` TEXT NOT NULL DEFAULT '[]', PRIMARY KEY(`id`))")
                db.query("SELECT id, workDays, freeDays, referenceDate, referenceType, workLabel, freeLabel, " +
                    "changes FROM shift_config").use { row ->
                    while (row.moveToNext()) {
                        // Igual que la lectura anterior: el rol original no se valida, se acota al calcular.
                        val base = ShiftPattern(row.getInt(1), row.getInt(2), row.getString(3),
                            ShiftConfigRules.parseReferenceType(row.getString(4)))
                        val legacyChanges = row.getString(7)
                        // Un historial ilegible ya fallaba al leerse; se conserva tal cual en vez de perderlo.
                        val changes = runCatching { ShiftChangeCodec.encode(ShiftChangeCodec.decode(legacyChanges)) }
                            .getOrDefault(legacyChanges)
                        db.execSQL(
                            "INSERT INTO shift_config_new (id, base, workLabel, freeLabel, changes) VALUES (?, ?, ?, ?, ?)",
                            arrayOf<Any?>(row.getInt(0), ShiftChangeCodec.encodePattern(base), row.getString(5),
                                row.getString(6), changes)
                        )
                    }
                }
                db.execSQL("DROP TABLE shift_config")
                db.execSQL("ALTER TABLE shift_config_new RENAME TO shift_config")
            }
        }

        /**
         * Catálogo de marcas. Las guardias pasan a ser sus dos primeras marcas, "DAY" y "NIGHT", con el
         * sol y la luna de siempre y el horario que la persona tenía configurado ([legacyHours], que
         * vivía en preferencias); ningún apunte se reescribe. Solo corre al actualizar: una instalación
         * nueva crea la base en la versión 6 y empieza con el catálogo vacío.
         */
        fun migration5To6(legacyHours: (GuardShift) -> String?) = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_MARKS)
                GuardShift.entries.forEach { shift ->
                    // Un horario ilegible o que no se pudo leer no impide actualizar: queda el original.
                    val hours = runCatching { GuardHours.parse(legacyHours(shift))?.text }.getOrNull() ?: shift.hours
                    val mark = Mark.guard(shift, hours)
                    db.execSQL(
                        "INSERT INTO marks (id, name, icon, letters, color, hours, position) VALUES (?, ?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(mark.id, mark.name, mark.icon, mark.letters, mark.color, mark.hours, mark.position)
                    )
                }
            }
        }

        /** Sin preferencias a mano (pruebas): las guardias quedan con su horario original. */
        val MIGRATION_5_6 = migration5To6 { null }

        // Las filas sin reglas conservan íntegro el aviso único de versiones anteriores.
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE marks ADD COLUMN defaultAlerts TEXT")
                db.execSQL("ALTER TABLE day_notes ADD COLUMN alerts TEXT")
                db.execSQL("ALTER TABLE day_notes ADD COLUMN alarmDate TEXT")
            }
        }

        // Igual que el createSql del esquema exportado 6.json; Room valida la tabla al abrir.
        private const val CREATE_MARKS = "CREATE TABLE IF NOT EXISTS `marks` (`id` TEXT NOT NULL, " +
            "`name` TEXT NOT NULL, `icon` TEXT NOT NULL, `letters` TEXT, `color` TEXT NOT NULL, " +
            "`hours` TEXT, `position` INTEGER NOT NULL, PRIMARY KEY(`id`))"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE?.let { return@synchronized it }
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rolendario_database"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                    migration5To6 { shift -> legacyGuardHours(context, shift) }, MIGRATION_6_7).build()
                INSTANCE = instance
                instance
            }
        }

        /** El horario que la versión 5 guardaba en preferencias para ese turno, si lo había. */
        private fun legacyGuardHours(context: Context, shift: GuardShift): String? =
            context.applicationContext.getSharedPreferences(AppPrefs.NAME, Context.MODE_PRIVATE).getString(
                if (shift == GuardShift.DAY) AppPrefs.LEGACY_GUARD_DAY_HOURS else AppPrefs.LEGACY_GUARD_NIGHT_HOURS, null
            )
    }
}
