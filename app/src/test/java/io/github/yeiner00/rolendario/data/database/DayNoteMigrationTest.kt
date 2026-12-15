package io.github.yeiner00.rolendario.data.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DayNoteMigrationTest {

    @Test fun `version 1 notes survive the yearly reminder migration`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-test.db"
        context.deleteDatabase(name)
        // Crea la base exactamente como la dejaba la versión 1 exportada.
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
            db.execSQL("INSERT INTO day_notes (id, date, text, reminderTime, reminderToken, delivered) VALUES ('n', '2026-10-20', 'Nota vieja', '08:00', 'tok', 1)")
            db.version = 1
        }
        val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7).build()
        try {
            val note = room.dayNoteDao().find("n")!!
            assertEquals("Nota vieja", note.text)
            assertEquals("08:00", note.reminderTime)
            assertFalse(note.repeatYearly)
            assertNull(note.deliveredOccurrence)
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun `version 2 notes survive the guard migration as plain notes`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-guard-test.db"
        context.deleteDatabase(name)
        val v2 = JSONObject(File("schemas/io.github.yeiner00.rolendario.data.database.AppDatabase/2.json").readText())
            .getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name).apply { parentFile?.mkdirs() }, null).use { db ->
            val entities = v2.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            val setup = v2.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO day_notes (id, date, text, reminderTime, reminderToken, delivered, repeatYearly) VALUES ('n', '2026-10-20', 'Cumple', '08:00', 'tok', 0, 1)")
            db.version = 2
        }
        val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7).build()
        try {
            val note = room.dayNoteDao().find("n")!!
            assertEquals("Cumple", note.text)
            assertEquals(true, note.repeatYearly)
            assertNull(note.guardShift)
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun `version 3 guards keep the hours they had`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-guard-hours-test.db"
        context.deleteDatabase(name)
        val v3 = JSONObject(File("schemas/io.github.yeiner00.rolendario.data.database.AppDatabase/3.json").readText())
            .getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name).apply { parentFile?.mkdirs() }, null).use { db ->
            val entities = v3.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            val setup = v3.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO day_notes (id, date, text, delivered, repeatYearly, guard) VALUES ('d', '2026-10-20', '', 0, 0, 'DAY')")
            db.execSQL("INSERT INTO day_notes (id, date, text, delivered, repeatYearly, guard) VALUES ('n', '2026-10-21', '', 0, 0, 'NIGHT')")
            db.execSQL("INSERT INTO day_notes (id, date, text, delivered, repeatYearly) VALUES ('a', '2026-10-21', 'Apunte', 0, 0)")
            db.version = 3
        }
        val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7).build()
        try {
            val dao = room.dayNoteDao()
            assertEquals("13:00–00:00", dao.find("d")!!.markHours)
            assertEquals("00:00–11:00", dao.find("n")!!.markHours)
            assertNull(dao.find("a")!!.markHours)
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }
}
