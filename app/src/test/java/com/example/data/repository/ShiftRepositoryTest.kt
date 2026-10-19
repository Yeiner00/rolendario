package com.example.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShiftRepositoryTest {
    private lateinit var database: AppDatabase

    @Before fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After fun tearDown() { database.close() }

    @Test fun `independent repositories preserve concurrent pattern labels and initialization`() = runBlocking {
        val patternRepository = ShiftRepository(database.shiftConfigDao())
        val labelsRepository = ShiftRepository(database.shiftConfigDao())
        val initialization = launch(Dispatchers.Default) { labelsRepository.checkAndPrepopulate() }
        listOf(
            async(Dispatchers.Default) { patternRepository.savePattern(6, 4, "2026-01-05", ReferenceType.FREE) },
            async(Dispatchers.Default) { labelsRepository.saveLabels("  Guardia ", " Descanso  ") }
        ).awaitAll()
        initialization.join()
        assertEquals(ShiftConfig(
            workDays = 6, freeDays = 4, referenceDate = "2026-01-05", referenceType = ReferenceType.FREE,
            workLabel = "Guardia", freeLabel = "Descanso"
        ), database.shiftConfigDao().getShiftConfigSuspended())
    }

    @Test fun `late initialization never replaces an existing configuration`() = runBlocking {
        val saved = ShiftConfig.DEFAULT.copy(workDays = 3, freeDays = 2, workLabel = "Noche")
        database.shiftConfigDao().insertOrUpdate(saved)
        ShiftRepository(database.shiftConfigDao()).checkAndPrepopulate()
        assertEquals(saved, database.shiftConfigDao().getShiftConfigSuspended())
    }

    @Test fun `failed pattern transaction rolls back its default insertion`() = runBlocking {
        database.openHelper.writableDatabase.execSQL("""
            CREATE TRIGGER reject_pattern BEFORE UPDATE ON shift_config
            WHEN NEW.workDays = 6
            BEGIN SELECT RAISE(ABORT, 'Simulated write failure'); END
        """.trimIndent())
        val failure = runCatching {
            ShiftRepository(database.shiftConfigDao()).savePattern(6, 4, "2026-01-05", ReferenceType.FREE)
        }.exceptionOrNull()
        assertNotNull("La escritura debe propagar su fallo", failure)
        assertNull("La inicialización forma parte de la transacción fallida", database.shiftConfigDao().getShiftConfigSuspended())
    }
}
