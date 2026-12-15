package io.github.yeiner00.rolendario.data.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.utils.LegacyChange
import io.github.yeiner00.rolendario.utils.LegacyConfig
import io.github.yeiner00.rolendario.utils.LegacyPattern
import io.github.yeiner00.rolendario.utils.LegacyShiftCalculator
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** La versión 5 convierte cada rol en tramos sin perder roles, cambios, etiquetas ni notas. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShiftConfigMigrationTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    /** Crea la base exactamente como la dejaba la versión 4 exportada. */
    private fun createVersion4(name: String, fill: (SQLiteDatabase) -> Unit) {
        context.deleteDatabase(name)
        val v4 = JSONObject(File("schemas/io.github.yeiner00.rolendario.data.database.AppDatabase/4.json").readText())
            .getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name).apply { parentFile?.mkdirs() }, null).use { db ->
            val entities = v4.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            val setup = v4.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            fill(db)
            db.version = 4
        }
    }

    private fun open(name: String) = Room.databaseBuilder(context, AppDatabase::class.java, name)
        .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4,
            AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7).build()

    // El historial tal como lo escribía la versión 4 (códec anterior a los tramos).
    private val version4Changes = """[{"effectiveFrom":"2026-07-15","pattern":{"workDays":8,"freeDays":8,""" +
        """"referenceDate":"2026-07-15","referenceType":"WORK"}},{"effectiveFrom":"2027-01-04","pattern":""" +
        """{"workDays":6,"freeDays":4,"referenceDate":"2027-01-06","referenceType":"FREE"}}]"""

    @Test fun `every role, change, label and note survives and paints the same calendar`() = runBlocking {
        val name = "migration-segments-test.db"
        createVersion4(name) { db ->
            db.execSQL("INSERT INTO shift_config (id, workDays, freeDays, referenceDate, referenceType, workLabel, freeLabel, changes) " +
                "VALUES (1, 5, 3, '2026-01-02', 'FREE', 'Guardia', 'Descanso', ?)", arrayOf(version4Changes))
            db.execSQL("INSERT INTO day_notes (id, date, text, delivered, repeatYearly, guard, guardHours) " +
                "VALUES ('n', '2026-10-20', 'Nota', 0, 1, 'DAY', '13:00–00:00')")
        }
        val room = open(name)
        try {
            val config = checkNotNull(room.shiftConfigDao().getShiftConfigSuspended())
            assertEquals(ShiftConfig(
                workDays = 5, freeDays = 3, referenceDate = "2026-01-02", referenceType = ReferenceType.FREE,
                workLabel = "Guardia", freeLabel = "Descanso", changes = listOf(
                    ShiftChange("2026-07-15", ShiftPattern(8, 8, "2026-07-15", ReferenceType.WORK)),
                    ShiftChange("2027-01-04", ShiftPattern(6, 4, "2027-01-06", ReferenceType.FREE))
                )), config)
            // Dos tramos sin nombre ni color propios: se ven con las etiquetas y colores de siempre.
            assertEquals(listOf(ShiftSegment(5, true), ShiftSegment(3, false)), config.base.segments)
            assertEquals(1, config.base.anchorSegment)
            val legacy = LegacyConfig(LegacyPattern(5, 3, "2026-01-02", ReferenceType.FREE), listOf(
                LegacyChange("2026-07-15", LegacyPattern(8, 8, "2026-07-15", ReferenceType.WORK)),
                LegacyChange("2027-01-04", LegacyPattern(6, 4, "2027-01-06", ReferenceType.FREE))
            ))
            val dates = List(900) { LocalDate.of(2025, 10, 1).plusDays(it.toLong()) }
            assertEquals(LegacyShiftCalculator.calculateGridIsWork(dates, legacy), ShiftCalculator.calculateGridIsWork(dates, config))
            assertEquals(List(900) { "Guardia" }.zip(LegacyShiftCalculator.calculateGridIsWork(dates, legacy))
                .map { (work, isWork) -> if (isWork) work else "Descanso" },
                ShiftCalculator.calculateGridStates(dates, config).map { config.nameOf(it.segment) })
            val note = checkNotNull(room.dayNoteDao().find("n"))
            assertEquals("Nota", note.text)
            assertEquals("13:00–00:00", note.markHours)
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun `out of range values migrate untouched and keep being bounded when painted`() = runBlocking {
        val name = "migration-segments-bounds-test.db"
        createVersion4(name) { db ->
            db.execSQL("INSERT INTO shift_config (id, workDays, freeDays, referenceDate, referenceType, workLabel, freeLabel, changes) " +
                "VALUES (1, 0, 99, 'no es fecha', 'BOTH', 'Trabajo', 'Libre', '[]')")
        }
        val room = open(name)
        try {
            val config = checkNotNull(room.shiftConfigDao().getShiftConfigSuspended())
            assertEquals(ShiftPattern(0, 99, "no es fecha", ReferenceType.WORK), config.base)
            val legacy = LegacyConfig(LegacyPattern(0, 99, "no es fecha", ReferenceType.WORK))
            val dates = List(120) { LocalDate.of(2026, 5, 1).plusDays(it.toLong()) }
            assertEquals(LegacyShiftCalculator.calculateGridIsWork(dates, legacy), ShiftCalculator.calculateGridIsWork(dates, config))
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun `an unreadable history is kept as it was instead of being dropped`() {
        val name = "migration-segments-broken-test.db"
        createVersion4(name) { db ->
            db.execSQL("INSERT INTO shift_config (id, workDays, freeDays, referenceDate, referenceType, workLabel, freeLabel, changes) " +
                "VALUES (1, 8, 8, '2026-05-19', 'WORK', 'Trabajo', 'Libre', 'roto')")
        }
        val room = open(name)
        try {
            val stored = room.openHelper.writableDatabase.query("SELECT base, changes FROM shift_config WHERE id = 1").use {
                it.moveToFirst()
                it.getString(0) to it.getString(1)
            }
            assertEquals("roto", stored.second)
            assertEquals(ShiftPattern(8, 8, "2026-05-19", ReferenceType.WORK),
                io.github.yeiner00.rolendario.data.ShiftChangeCodec.decodePattern(stored.first))
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun `a fresh install from version 1 reaches version 5 with the default role`() = runBlocking {
        val name = "migration-segments-v1-test.db"
        context.deleteDatabase(name)
        val v1 = JSONObject(File("schemas/io.github.yeiner00.rolendario.data.database.AppDatabase/1.json").readText())
            .getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name).apply { parentFile?.mkdirs() }, null).use { db ->
            val entities = v1.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            val setup = v1.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO shift_config (id, workDays, freeDays, referenceDate, referenceType, workLabel, freeLabel, changes) " +
                "VALUES (1, 4, 4, '2026-03-01', 'WORK', 'Trabajo', 'Libre', '[]')")
            db.version = 1
        }
        val room = open(name)
        try {
            assertEquals(ShiftConfig(workDays = 4, freeDays = 4, referenceDate = "2026-03-01"),
                room.shiftConfigDao().getShiftConfigSuspended())
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }
}
