package io.github.yeiner00.rolendario.data.repository

import io.github.yeiner00.rolendario.data.entity.copyRole
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.dao.ShiftConfigDao
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShiftRepositoryTest {
    private lateinit var database: AppDatabase
    private var pausedWrite: PausedSqlWrite? = null

    @Before fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java
        ).allowMainThreadQueries().setQueryCallback({ sql, _ -> pausedWrite?.onQuery(sql) },
            java.util.concurrent.Executor { it.run() }).build()
    }

    @After fun tearDown() { database.close() }

    @Test fun `independent repositories preserve concurrent pattern labels and initialization`() = runBlocking {
        val patternRepository = ShiftRepository(database.shiftConfigDao())
        val labelsStarted = CompletableDeferred<Unit>()
        val initializationStarted = CompletableDeferred<Unit>()
        val actual = database.shiftConfigDao()
        val labelsRepository = ShiftRepository(object : ShiftConfigDao by actual {
            override suspend fun saveLabels(workLabel: String, freeLabel: String): ShiftConfig {
                labelsStarted.complete(Unit)
                return actual.saveLabels(workLabel, freeLabel)
            }
            override suspend fun insertIfAbsent(config: ShiftConfig) {
                initializationStarted.complete(Unit)
                actual.insertIfAbsent(config)
            }
        })
        val pause = PausedSqlWrite("UPDATE shift_config SET base")
        pausedWrite = pause
        val pattern = async(Dispatchers.Default) { patternRepository.savePattern(6, 4, "2026-01-05", ReferenceType.FREE) }
        try {
            pause.awaitReached()
            val labels = async(Dispatchers.Default) { labelsRepository.saveLabels("  Guardia ", " Descanso  ") }
            val initialization = async(Dispatchers.Default) { labelsRepository.checkAndPrepopulate() }
            try {
                withTimeout(5_000) { labelsStarted.await(); initializationStarted.await() }
                assertFalse(pattern.isCompleted)
                assertFalse(labels.isCompleted)
                assertFalse(initialization.isCompleted)
            } finally { pause.close() }
            labels.await()
            initialization.await()
        } finally { pause.close() }
        pattern.await()
        assertEquals(ShiftConfig(
            workDays = 6, freeDays = 4, referenceDate = "2026-01-05", referenceType = ReferenceType.FREE,
            workLabel = "Guardia", freeLabel = "Descanso"
        ), database.shiftConfigDao().getShiftConfigSuspended())
    }

    @Test fun `late initialization never replaces an existing configuration`() = runBlocking {
        val saved = ShiftConfig.DEFAULT.copyRole(workDays = 3, freeDays = 2, workLabel = "Noche")
        database.shiftConfigDao().insertIfAbsent(saved)
        ShiftRepository(database.shiftConfigDao()).checkAndPrepopulate()
        assertEquals(saved, database.shiftConfigDao().getShiftConfigSuspended())
    }

    @Test fun `failed pattern transaction rolls back its default insertion`() = runBlocking {
        database.openHelper.writableDatabase.execSQL("""
            CREATE TRIGGER reject_pattern BEFORE UPDATE ON shift_config
            WHEN instr(NEW.base, '"days":6,') > 0
            BEGIN SELECT RAISE(ABORT, 'Simulated write failure'); END
        """.trimIndent())
        val failure = runCatching {
            ShiftRepository(database.shiftConfigDao()).savePattern(6, 4, "2026-01-05", ReferenceType.FREE)
        }.exceptionOrNull()
        assertNotNull("La escritura debe propagar su fallo", failure)
        assertNull("La inicialización forma parte de la transacción fallida", database.shiftConfigDao().getShiftConfigSuspended())
    }
}
