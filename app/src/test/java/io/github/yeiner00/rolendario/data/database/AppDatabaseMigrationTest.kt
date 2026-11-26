package io.github.yeiner00.rolendario.data.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.json.JSONObject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppDatabaseMigrationTest {

    // Los fixtures antiguos son modelos de prueba; los destinos v5/v6 se
    // contrastan contra sus esquemas exportados reales, sin inventar JSON legacy.
    private data class Column(val type: String, val notNull: Boolean, val default: String?, val primaryKey: Int)

    private fun columns(db: SupportSQLiteDatabase): Map<String, Column> = buildMap {
        db.query("PRAGMA table_info(shift_config)").use { cursor ->
            while (cursor.moveToNext()) {
                put(cursor.getString(cursor.getColumnIndexOrThrow("name")), Column(
                    cursor.getString(cursor.getColumnIndexOrThrow("type")),
                    cursor.getInt(cursor.getColumnIndexOrThrow("notnull")) != 0,
                    cursor.getString(cursor.getColumnIndexOrThrow("dflt_value")),
                    cursor.getInt(cursor.getColumnIndexOrThrow("pk"))
                ))
            }
        }
    }

    private fun exportedCreateSql(version: Int): String {
        val file = File("schemas/io.github.yeiner00.rolendario.data.database.AppDatabase/$version.json")
        check(file.isFile) { "Falta el esquema exportado: ${file.absolutePath}" }
        return JSONObject(file.readText()).getJSONObject("database")
            .getJSONArray("entities").getJSONObject(0).getString("createSql")
            .replace("\${TABLE_NAME}", "shift_config")
    }

    private fun assertExportedSchema(db: SupportSQLiteDatabase, version: Int) {
        val expected = createInMemoryDb()
        try {
            expected.execSQL(exportedCreateSql(version))
            assertEquals("Esquema v$version", columns(expected), columns(db))
            db.query("PRAGMA foreign_key_check").use { assertEquals(0, it.count) }
            db.query("PRAGMA integrity_check").use { assertTrue(it.moveToFirst()); assertEquals("ok", it.getString(0)) }
        } finally { expected.close() }
    }

    // El motor nativo del host puede ser moderno aun usando un SDK antiguo.
    // Este guard comprueba portabilidad de SQL; no simula un dispositivo antiguo.
    private fun portableSql(db: SupportSQLiteDatabase): SupportSQLiteDatabase = object : SupportSQLiteDatabase by db {
        private fun checkSql(sql: String) {
            require(!Regex("\\bDROP\\s+COLUMN\\b", RegexOption.IGNORE_CASE).containsMatchIn(sql)) {
                "SQL no disponible en SQLite anterior a 3.35: $sql"
            }
        }
        override fun execSQL(sql: String) { checkSql(sql); db.execSQL(sql) }
        override fun execSQL(sql: String, bindArgs: Array<out Any?>) { checkSql(sql); db.execSQL(sql, bindArgs) }
    }

    private fun getMigration(name: String): Migration {
        // Los campos son private static final en AppDatabase (ver javap): no están en Companion.
        val field = AppDatabase::class.java.getDeclaredField(name)
        field.isAccessible = true
        return field.get(null) as Migration
    }

    private fun createInMemoryDb(): SupportSQLiteDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val openHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(
                        db: SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int,
                    ) = Unit
                })
                .build(),
        )
        return openHelper.writableDatabase
    }

    private fun createShiftConfigV2(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS shift_config (" +
                "id INTEGER NOT NULL PRIMARY KEY, " +
                "workDays INTEGER NOT NULL, " +
                "freeDays INTEGER NOT NULL, " +
                "referenceDate TEXT NOT NULL, " +
                "referenceType TEXT NOT NULL, " +
                "workColorArgb INTEGER NOT NULL, " +
                "freeColorArgb INTEGER NOT NULL, " +
                "showPayDates INTEGER NOT NULL, " +
                "payDateIndicatorStyle TEXT NOT NULL)",
        )
    }

    private fun createShiftConfigV3(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS shift_config (" +
                "id INTEGER NOT NULL PRIMARY KEY, " +
                "workDays INTEGER NOT NULL, " +
                "freeDays INTEGER NOT NULL, " +
                "referenceDate TEXT NOT NULL, " +
                "referenceType TEXT NOT NULL, " +
                "workColorArgb INTEGER NOT NULL, " +
                "freeColorArgb INTEGER NOT NULL, " +
                "workLabel TEXT NOT NULL DEFAULT 'Trabajo', " +
                "freeLabel TEXT NOT NULL DEFAULT 'Libre', " +
                "showPayDates INTEGER NOT NULL, " +
                "payDateIndicatorStyle TEXT NOT NULL)",
        )
    }

    private fun createLegacyTables(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS user_events (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "title TEXT NOT NULL, " +
                "description TEXT NOT NULL, " +
                "date TEXT NOT NULL, " +
                "time TEXT NOT NULL, " +
                "reminderMinutes INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS custom_pay_dates (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "date TEXT NOT NULL, " +
                "label TEXT NOT NULL)",
        )
    }

    private fun tableExists(db: SupportSQLiteDatabase, table: String): Boolean {
        val cursor = db.query("SELECT count(*) FROM sqlite_master WHERE type='table' AND name='$table'")
        cursor.moveToFirst()
        val count = cursor.getLong(0)
        cursor.close()
        return count > 0
    }

    @Test
    fun `migrate 3 to 4 drops legacy tables`() {
        val db = createInMemoryDb()
        createShiftConfigV3(db)
        createLegacyTables(db)
        db.execSQL(
            "INSERT INTO shift_config (id, workDays, freeDays, referenceDate, referenceType, " +
                "workColorArgb, freeColorArgb, workLabel, freeLabel, showPayDates, payDateIndicatorStyle) " +
                "VALUES (1, 6, 4, '2026-01-05', 'FREE', 0, 0, 'Trabajo', 'Descanso', 1, 'DOT')",
        )
        db.execSQL("INSERT INTO user_events (title, description, date, time, reminderMinutes) VALUES ('t', 'd', '2026-01-01', '', -1)")
        db.execSQL("INSERT INTO custom_pay_dates (date, label) VALUES ('2026-01-15', 'Quincena')")

        getMigration("MIGRATION_3_4").migrate(db)

        // shift_config conserva su fila
        val cursor = db.query("SELECT workDays, freeDays FROM shift_config WHERE id = 1")
        assertTrue(cursor.moveToFirst())
        assertEquals(6, cursor.getInt(0))
        assertEquals(4, cursor.getInt(1))
        cursor.close()

        // user_events/custom_pay_dates ya no existen (query a sqlite_master devuelve 0 filas)
        assertEquals(false, tableExists(db, "user_events"))
        assertEquals(false, tableExists(db, "custom_pay_dates"))
        assertEquals(true, tableExists(db, "shift_config"))
        db.close()
    }

    @Test
    fun `migrate 2 to 3 adds label columns`() {
        val db = createInMemoryDb()
        createShiftConfigV2(db)
        db.execSQL(
            "INSERT INTO shift_config (id, workDays, freeDays, referenceDate, referenceType, " +
                "workColorArgb, freeColorArgb, showPayDates, payDateIndicatorStyle) " +
                "VALUES (1, 6, 4, '2026-01-05', 'WORK', 0, 0, 1, 'DOT')",
        )

        getMigration("MIGRATION_2_3").migrate(db)

        val pragma = db.query("PRAGMA table_info(shift_config)")
        val columns = mutableSetOf<String>()
        while (pragma.moveToNext()) {
            columns.add(pragma.getString(pragma.getColumnIndex("name")))
        }
        pragma.close()
        assertTrue(columns.contains("workLabel"))
        assertTrue(columns.contains("freeLabel"))

        val cursor = db.query("SELECT workDays, workLabel, freeLabel FROM shift_config WHERE id = 1")
        assertTrue(cursor.moveToFirst())
        assertEquals(6, cursor.getInt(0))
        assertEquals("Trabajo", cursor.getString(1))
        assertEquals("Libre", cursor.getString(2))
        cursor.close()
        db.close()
    }

    @Test
    fun `migrate 1 to 4 chain preserves config`() {
        val db = createInMemoryDb()
        createShiftConfigV2(db)
        createLegacyTables(db)
        db.execSQL(
            "INSERT INTO shift_config (id, workDays, freeDays, referenceDate, referenceType, " +
                "workColorArgb, freeColorArgb, showPayDates, payDateIndicatorStyle) " +
                "VALUES (1, 5, 3, '2026-02-01', 'WORK', 0, 0, 1, 'DOT')",
        )
        db.execSQL("INSERT INTO user_events (title, description, date, time, reminderMinutes) VALUES ('t', 'd', '2026-01-01', '', -1)")
        db.execSQL("INSERT INTO custom_pay_dates (date, label) VALUES ('2026-01-15', 'Quincena')")

        getMigration("MIGRATION_1_3").migrate(db)
        getMigration("MIGRATION_3_4").migrate(db)

        val cursor = db.query("SELECT workDays, freeDays FROM shift_config WHERE id = 1")
        assertTrue(cursor.moveToFirst())
        assertEquals(5, cursor.getInt(0))
        assertEquals(3, cursor.getInt(1))
        cursor.close()

        assertEquals(false, tableExists(db, "user_events"))
        assertEquals(false, tableExists(db, "custom_pay_dates"))
        db.close()
    }

    @Test
    fun `migrate 4 to 5 drops pay columns`() {
        val db = createInMemoryDb()
        createShiftConfigV3(db)
        db.execSQL(
            "INSERT INTO shift_config (id, workDays, freeDays, referenceDate, referenceType, " +
                "workColorArgb, freeColorArgb, workLabel, freeLabel, showPayDates, payDateIndicatorStyle) " +
                "VALUES (1, 6, 4, '2026-01-05', 'FREE', 0, 0, 'Trabajo', 'Descanso', 1, 'DOT')",
        )

        getMigration("MIGRATION_4_5").migrate(portableSql(db))
        assertExportedSchema(db, 5)

        val pragma = db.query("PRAGMA table_info(shift_config)")
        val columns = mutableSetOf<String>()
        while (pragma.moveToNext()) {
            columns.add(pragma.getString(pragma.getColumnIndex("name")))
        }
        pragma.close()
        assertEquals(false, columns.contains("showPayDates"))
        assertEquals(false, columns.contains("payDateIndicatorStyle"))
        assertTrue(columns.contains("workLabel"))
        assertTrue(columns.contains("freeLabel"))

        val cursor = db.query("SELECT workDays, referenceDate FROM shift_config WHERE id = 1")
        assertTrue(cursor.moveToFirst())
        assertEquals(6, cursor.getInt(0))
        assertEquals("2026-01-05", cursor.getString(1))
        cursor.close()
        db.close()
    }

    @Test
    fun `migrate 5 to 6 drops color columns`() {
        val db = createInMemoryDb()
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS shift_config (" +
                "id INTEGER NOT NULL PRIMARY KEY, " +
                "workDays INTEGER NOT NULL, " +
                "freeDays INTEGER NOT NULL, " +
                "referenceDate TEXT NOT NULL, " +
                "referenceType TEXT NOT NULL, " +
                "workColorArgb INTEGER NOT NULL, " +
                "freeColorArgb INTEGER NOT NULL, " +
                "workLabel TEXT NOT NULL DEFAULT 'Trabajo', " +
                "freeLabel TEXT NOT NULL DEFAULT 'Libre')",
        )
        db.execSQL(
            "INSERT INTO shift_config (id, workDays, freeDays, referenceDate, referenceType, " +
                "workColorArgb, freeColorArgb, workLabel, freeLabel) " +
                "VALUES (1, 6, 4, '2026-01-05', 'FREE', 1, 2, 'Trabajo', 'Descanso')",
        )

        getMigration("MIGRATION_5_6").migrate(portableSql(db))
        assertExportedSchema(db, 6)

        val pragma = db.query("PRAGMA table_info(shift_config)")
        val columns = mutableSetOf<String>()
        while (pragma.moveToNext()) {
            columns.add(pragma.getString(pragma.getColumnIndex("name")))
        }
        pragma.close()
        assertEquals(false, columns.contains("workColorArgb"))
        assertEquals(false, columns.contains("freeColorArgb"))
        assertTrue(columns.contains("workLabel"))

        val cursor = db.query("SELECT workDays, referenceDate, workLabel FROM shift_config WHERE id = 1")
        assertTrue(cursor.moveToFirst())
        assertEquals(6, cursor.getInt(0))
        assertEquals("2026-01-05", cursor.getString(1))
        assertEquals("Trabajo", cursor.getString(2))
        cursor.close()
        db.close()
    }

    @Test
    fun `re-running labels migration is no-op`() {
        val db = createInMemoryDb()
        createShiftConfigV2(db)
        db.execSQL("INSERT INTO shift_config (id, workDays, freeDays, referenceDate, referenceType, workColorArgb, freeColorArgb, showPayDates, payDateIndicatorStyle) VALUES (1, 6, 4, '2026-01-05', 'WORK', 0, 0, 1, 'DOT')")
        getMigration("MIGRATION_2_3").migrate(db)
        getMigration("MIGRATION_2_3").migrate(db)
        val cursor = db.query("SELECT workLabel, freeLabel FROM shift_config WHERE id = 1")
        assertTrue(cursor.moveToFirst())
        assertEquals("Trabajo", cursor.getString(0))
        assertEquals("Libre", cursor.getString(1))
        cursor.close()
        db.close()
    }

    @Test
    fun `modeled legacy chains preserve all current fields through version 6`() {
        for (startVersion in 1..5) {
            val db = createInMemoryDb()
            try {
                when (startVersion) {
                    1, 2 -> createShiftConfigV2(db)
                    3, 4 -> createShiftConfigV3(db)
                    5 -> db.execSQL(exportedCreateSql(5))
                }
                val seededColumns = columns(db).keys
                val values = mapOf(
                    "id" to "1", "workDays" to "6", "freeDays" to "4",
                    "referenceDate" to "'2026-01-05'", "referenceType" to "'FREE'",
                    "workLabel" to "'Guardia'", "freeLabel" to "'Descanso'",
                    "workColorArgb" to "123", "freeColorArgb" to "456",
                    "showPayDates" to "1", "payDateIndicatorStyle" to "'DOT'"
                )
                db.execSQL("INSERT INTO shift_config (${seededColumns.joinToString()}) VALUES (${seededColumns.joinToString { values.getValue(it) }})")
                val migrated = portableSql(db)
                if (startVersion <= 2) getMigration("MIGRATION_${startVersion}_3").migrate(migrated)
                if (startVersion <= 3) getMigration("MIGRATION_3_4").migrate(migrated)
                if (startVersion <= 4) getMigration("MIGRATION_4_5").migrate(migrated)
                getMigration("MIGRATION_5_6").migrate(migrated)
                assertExportedSchema(db, 6)
                db.query("SELECT id, workDays, freeDays, referenceDate, referenceType, workLabel, freeLabel FROM shift_config").use {
                    assertTrue("Fila preservada desde v$startVersion", it.moveToFirst())
                    assertEquals(listOf("1", "6", "4", "2026-01-05", "FREE",
                        if (startVersion <= 2) "Trabajo" else "Guardia",
                        if (startVersion <= 2) "Libre" else "Descanso"), (0..6).map(it::getString))
                    assertEquals(1, it.count)
                }
            } finally { db.close() }
        }
    }

    @Test
    fun `Room validates migrated version 4 and 5 databases on opening`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        for (version in 4..5) {
            val name = "migration-test-v$version.db"
            context.deleteDatabase(name)
            val legacy = FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
                    .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            if (version == 4) createShiftConfigV3(db) else db.execSQL(exportedCreateSql(5))
                        }
                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }).build()
            )
            try {
                val db = legacy.writableDatabase
                val payColumns = if (version == 4) ", showPayDates, payDateIndicatorStyle" else ""
                val payValues = if (version == 4) ", 1, 'DOT'" else ""
                db.execSQL("""
                    INSERT INTO shift_config
                        (id, workDays, freeDays, referenceDate, referenceType, workColorArgb, freeColorArgb, workLabel, freeLabel$payColumns)
                    VALUES (1, 6, 4, '2026-01-05', 'FREE', 123, 456, 'Guardia', 'Descanso'$payValues)
                """.trimIndent())
            } finally { legacy.close() }
            val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(getMigration("MIGRATION_4_5"), getMigration("MIGRATION_5_6"), getMigration("MIGRATION_6_7"), getMigration("MIGRATION_7_8")).build()
            try {
                val row = room.shiftConfigDao().getShiftConfigSuspended()
                assertEquals(io.github.yeiner00.rolendario.data.entity.ShiftConfig(
                    workDays = 6, freeDays = 4, referenceDate = "2026-01-05",
                    referenceType = io.github.yeiner00.rolendario.data.entity.ReferenceType.FREE,
                    workLabel = "Guardia", freeLabel = "Descanso"
                ), row)
            } finally { room.close(); context.deleteDatabase(name) }
        }
    }

    @Test
    fun `version 6 migrates to 7 without changing shift configuration and notes survive reopening`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-notes-v6.db"
        context.deleteDatabase(name)
        val legacy = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) { db.execSQL(exportedCreateSql(6)) }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build()
        )
        legacy.writableDatabase.execSQL("INSERT INTO shift_config VALUES (1, 6, 4, '2026-01-05', 'FREE', 'Guardia', 'Descanso')")
        legacy.close()
        fun open() = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(getMigration("MIGRATION_6_7"), getMigration("MIGRATION_7_8")).build()
        val note = io.github.yeiner00.rolendario.data.entity.DayNote("note-1", "2026-10-19", "Lavamos la lancha")
        val first = open()
        try {
            assertEquals("Guardia", first.shiftConfigDao().getShiftConfigSuspended()!!.workLabel)
            assertEquals(6, first.shiftConfigDao().getShiftConfigSuspended()!!.workDays)
            first.dayNoteDao().save(note)
        } finally { first.close() }
        val reopened = open()
        try {
            assertEquals(note, reopened.dayNoteDao().find(note.id))
            assertEquals("Descanso", reopened.shiftConfigDao().getShiftConfigSuspended()!!.freeLabel)
        } finally { reopened.close(); context.deleteDatabase(name) }
    }

    @Test
    fun `version 7 migrates to 8 preserving the original role labels and all note fields`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "migration-history-v7.db"
        context.deleteDatabase(name)
        val legacy = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        val schema = JSONObject(File("schemas/io.github.yeiner00.rolendario.data.database.AppDatabase/7.json").readText())
                            .getJSONObject("database").getJSONArray("entities")
                        for (index in 0 until schema.length()) {
                            val entity = schema.getJSONObject(index)
                            val table = entity.getString("tableName")
                            db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                            val indices = entity.optJSONArray("indices") ?: continue
                            for (indexOfIndex in 0 until indices.length()) {
                                db.execSQL(indices.getJSONObject(indexOfIndex).getString("createSql")
                                    .replace("\${TABLE_NAME}", table))
                            }
                        }
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                }).build()
        )
        try {
            legacy.writableDatabase.execSQL("""
                INSERT INTO shift_config
                    (id, workDays, freeDays, referenceDate, referenceType, workLabel, freeLabel)
                VALUES (1, 6, 4, '2026-01-05', 'FREE', 'Guardia', 'Descanso')
            """.trimIndent())
            legacy.writableDatabase.execSQL("""
                INSERT INTO day_notes (id, date, text, reminderTime, reminderToken, delivered)
                VALUES ('note-v7', '2026-07-14', 'Detalle anterior al cambio', '08:30', 'token-v7', 1)
            """.trimIndent())
        } finally { legacy.close() }
        fun open() = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(getMigration("MIGRATION_7_8")).build()
        val expected = io.github.yeiner00.rolendario.data.entity.ShiftConfig(
            workDays = 6, freeDays = 4, referenceDate = "2026-01-05",
            referenceType = io.github.yeiner00.rolendario.data.entity.ReferenceType.FREE,
            workLabel = "Guardia", freeLabel = "Descanso"
        )
        val expectedNote = io.github.yeiner00.rolendario.data.entity.DayNote(
            "note-v7", "2026-07-14", "Detalle anterior al cambio", "08:30", "token-v7", true
        )
        val migrated = open()
        try {
            assertEquals(expected, migrated.shiftConfigDao().getShiftConfigSuspended())
            assertEquals(expectedNote, migrated.dayNoteDao().find(expectedNote.id))
            assertExportedSchema(migrated.openHelper.writableDatabase, 8)
            migrated.openHelper.writableDatabase.query("SELECT changes FROM shift_config WHERE id = 1").use {
                assertTrue(it.moveToFirst())
                assertEquals("[]", it.getString(0))
            }
        } finally { migrated.close() }
        val reopened = open()
        try {
            assertEquals(expected, reopened.shiftConfigDao().getShiftConfigSuspended())
            assertEquals(expectedNote, reopened.dayNoteDao().find(expectedNote.id))
        } finally { reopened.close(); context.deleteDatabase(name) }
    }
}
