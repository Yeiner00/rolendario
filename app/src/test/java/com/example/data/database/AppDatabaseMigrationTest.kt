package com.example.data.database

import android.content.Context
import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppDatabaseMigrationTest {

    // Las migraciones (private) se obtienen por reflexión mínima con el helper
    // getMigration(). Los helpers createShiftConfigV* modelan esquemas antiguos
    // a mano; solo la entidad actual debe coincidir con el esquema exportado en
    // app/schemas/com.example.data.database.AppDatabase/.
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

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

        getMigration("MIGRATION_4_5").migrate(db)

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

        getMigration("MIGRATION_5_6").migrate(db)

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
}
