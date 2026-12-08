package io.github.yeiner00.rolendario.data.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppDatabaseSchemaTest {

    @Test fun `a fresh database matches the exported schema of its version`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "schema-test.db"
        context.deleteDatabase(name)
        val database = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        try {
            val sqlite = database.openHelper.writableDatabase
            val file = File("schemas/io.github.yeiner00.rolendario.data.database.AppDatabase/${sqlite.version}.json")
            assertTrue("Falta el esquema exportado de la versión ${sqlite.version}", file.isFile)
            val exported = JSONObject(file.readText()).getJSONObject("database")
            assertEquals(sqlite.version, exported.getInt("version"))
            val identity = sqlite.query("SELECT identity_hash FROM room_master_table WHERE id = 42").use {
                assertTrue(it.moveToFirst())
                it.getString(0)
            }
            assertEquals("El esquema exportado debe coincidir con las entidades",
                exported.getString("identityHash"), identity)
            val tables = (0 until exported.getJSONArray("entities").length())
                .map { exported.getJSONArray("entities").getJSONObject(it).getString("tableName") }
            assertEquals(listOf("shift_config", "day_notes", "marks"), tables)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}
