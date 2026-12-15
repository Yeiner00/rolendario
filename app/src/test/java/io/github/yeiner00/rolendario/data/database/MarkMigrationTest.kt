package io.github.yeiner00.rolendario.data.database

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.AppPrefs
import io.github.yeiner00.rolendario.data.entity.DayMark
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.toDayNoteCounts
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * La versión 6 crea el catálogo de marcas: quien actualiza conserva sus guardias tal cual,
 * con el horario que tenía configurado; quien instala empieza con el catálogo vacío.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MarkMigrationTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    /** Crea la base exactamente como la dejaba la versión 5 exportada. */
    private fun createVersion5(name: String, fill: (SQLiteDatabase) -> Unit) {
        context.deleteDatabase(name)
        val v5 = JSONObject(File("schemas/io.github.yeiner00.rolendario.data.database.AppDatabase/5.json").readText())
            .getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name).apply { parentFile?.mkdirs() }, null).use { db ->
            val entities = v5.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            val setup = v5.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            fill(db)
            db.version = 5
        }
    }

    private fun open(name: String, legacyHours: (GuardShift) -> String? = { null }) =
        Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5, AppDatabase.migration5To6(legacyHours), AppDatabase.MIGRATION_6_7).build()

    /** Un año de guardias de un oficial, con horarios propios, notas, avisos y un rol. */
    private fun fillWithRealisticData(db: SQLiteDatabase) {
        db.execSQL("INSERT INTO shift_config (id, base, workLabel, freeLabel, changes) VALUES " +
            "(1, '{\"segments\":[{\"type\":\"WORK\",\"days\":5},{\"type\":\"FREE\",\"days\":3}],\"anchorDate\":\"2026-01-02\",\"anchorIndex\":0}', " +
            "'Trabajo', 'Libre', '[]')")
        val insert = "INSERT INTO day_notes (id, date, text, reminderTime, reminderToken, delivered, repeatYearly, " +
            "deliveredOccurrence, guard, guardHours) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
        // Guardias de día y de noche, con el horario original y con horarios propios.
        db.execSQL(insert, arrayOf<Any?>("d1", "2026-10-01", "", null, null, 0, 0, null, "DAY", "13:00–00:00"))
        db.execSQL(insert, arrayOf<Any?>("d2", "2026-10-05", "", null, null, 0, 0, null, "DAY", "14:00–01:00"))
        db.execSQL(insert, arrayOf<Any?>("n1", "2026-10-02", "", null, null, 0, 0, null, "NIGHT", "00:00–11:00"))
        db.execSQL(insert, arrayOf<Any?>("n2", "2026-10-09", "", null, null, 0, 0, null, "NIGHT", "01:00–12:00"))
        // Guardia sin horario guardado: se conserva sin horas.
        db.execSQL(insert, arrayOf<Any?>("n3", "2026-10-12", "", null, null, 0, 0, null, "NIGHT", null))
        // El mismo día de una guardia: un apunte, un aviso entregado y uno pendiente.
        db.execSQL(insert, arrayOf<Any?>("a1", "2026-10-05", "Relevo a las 14:00", null, null, 0, 0, null, null, null))
        db.execSQL(insert, arrayOf<Any?>("r1", "2026-10-05", "Llevar uniforme", "07:00", "tok-1", 1, 0, null, null, null))
        db.execSQL(insert, arrayOf<Any?>("r2", "2026-12-24", "Cena", "18:30", "tok-2", 0, 0, null, null, null))
        db.execSQL(insert, arrayOf<Any?>("y1", "2025-03-14", "Cumple de mamá", "08:00", "tok-3", 0, 1, "2026-03-14", null, null))
    }

    private fun Cursor.rows(): List<List<String?>> = buildList {
        while (moveToNext()) add((0 until columnCount).map { if (isNull(it)) null else getString(it) })
    }

    private fun snapshot(db: SQLiteDatabase) =
        db.rawQuery("SELECT * FROM day_notes ORDER BY rowid", null).use { it.rows() } to
            db.rawQuery("SELECT * FROM shift_config ORDER BY id", null).use { it.rows() }

    private fun snapshot(db: SupportSQLiteDatabase) =
        db.query("SELECT * FROM day_notes ORDER BY rowid").use { it.rows() } to
            db.query("SELECT * FROM shift_config ORDER BY id").use { it.rows() }

    @Test fun `every guard, note and role survives untouched and the guards become marks`() = runBlocking {
        val name = "migration-marks-test.db"
        var before: Pair<List<List<String?>>, List<List<String?>>>? = null
        createVersion5(name) { db -> fillWithRealisticData(db); before = snapshot(db) }
        // El horario que la persona había configurado para las guardias nuevas.
        val room = open(name) { if (it == GuardShift.DAY) "14:00–01:00" else "01:00–12:00" }
        try {
            // v7 agrega dos campos nulos, sin activar avisos ni alterar ninguna columna anterior.
            val (notes, roles) = requireNotNull(before)
            val expected = notes.map { it + listOf(null, null) } to roles
            assertEquals("Ningún apunte ni rol cambia", expected, snapshot(room.openHelper.writableDatabase))
            assertEquals(listOf(
                Mark("DAY", "Guardia de día", "sun", null, "orange", "14:00–01:00", 0),
                Mark("NIGHT", "Guardia de noche", "moon", null, "blue", "01:00–12:00", 1)
            ), room.markDao().observeAll().first())

            val dao = room.dayNoteDao()
            // Cada guardia se ve igual que antes: mismo turno, mismo horario.
            mapOf("d1" to "13:00–00:00", "d2" to "14:00–01:00", "n1" to "00:00–11:00", "n2" to "01:00–12:00",
                "n3" to null).forEach { (id, hours) ->
                assertEquals(id, hours, dao.find(id)!!.guardHoursText)
            }
            assertEquals(GuardShift.DAY, dao.find("d2")!!.guardShift)
            assertEquals(GuardShift.NIGHT, dao.find("n3")!!.guardShift)

            val counts = dao.observeAll().first().groupBy { it.date }.mapValues { it.value.toDayNoteCounts() }
            assertEquals(DayNoteCounts(notes = 2, reminders = 0, marks = listOf(DayMark("DAY", "14:00–01:00"))), counts["2026-10-05"])
            assertEquals(GuardShift.DAY, counts.getValue("2026-10-05").guard)
            assertEquals(DayNoteCounts(marks = listOf(DayMark("NIGHT", "01:00–12:00"))), counts["2026-10-09"])
            assertEquals(DayNoteCounts(reminders = 1), counts["2026-12-24"])
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun `guards keep their original hours when none were configured or they cannot be read`() = runBlocking {
        listOf<(GuardShift) -> String?>({ null }, { "no es horario" }, { error("preferencias ilegibles") }).forEachIndexed { i, legacy ->
            val name = "migration-marks-defaults-$i.db"
            createVersion5(name) {}
            val room = open(name, legacy)
            try {
                assertEquals(listOf("13:00–00:00", "00:00–11:00"), room.markDao().observeAll().first().map { it.hours })
            } finally {
                room.close()
                context.deleteDatabase(name)
            }
        }
    }

    @Test fun `a fresh install starts with an empty catalog`() = runBlocking {
        val name = "fresh-marks-test.db"
        context.deleteDatabase(name)
        val room = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        try {
            assertTrue(room.markDao().observeAll().first().isEmpty())
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun `the app database copies the guard hours saved in preferences once`() = runBlocking {
        val prefs = context.getSharedPreferences(AppPrefs.NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(AppPrefs.LEGACY_GUARD_DAY_HOURS, "12:00–23:00")
            .putString(AppPrefs.LEGACY_GUARD_NIGHT_HOURS, "23:00–10:00").commit()
        // La instancia compartida se cierra y se descarta: este test reemplaza su archivo, y
        // restaurarla dejaría a los tests siguientes con una conexión a un archivo borrado.
        val field = AppDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }
        (field.get(null) as AppDatabase?)?.close()
        field.set(null, null)
        context.deleteDatabase("rolendario_database")
        createVersion5("rolendario_database", ::fillWithRealisticData)
        val database = AppDatabase.getDatabase(context)
        try {
            assertEquals(listOf("12:00–23:00", "23:00–10:00"), database.markDao().observeAll().first().map { it.hours })
            assertEquals("14:00–01:00", database.dayNoteDao().find("d2")!!.markHours)
        } finally {
            database.close()
            field.set(null, null)
            context.deleteDatabase("rolendario_database")
            prefs.edit().clear().commit()
        }
    }
}
