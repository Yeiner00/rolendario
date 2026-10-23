package com.example.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.entity.DayNote
import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftChange
import com.example.data.entity.ShiftConfig
import com.example.data.entity.ShiftPattern
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShiftHistoryPersistenceTest {
    private lateinit var database: AppDatabase
    private lateinit var repository: ShiftRepository
    private val original = ShiftConfig(
        workDays = 8, freeDays = 8, referenceDate = "2026-01-01",
        referenceType = ReferenceType.WORK, workLabel = "Guardia", freeLabel = "Descanso"
    )

    @Before fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java
        ).build()
        repository = ShiftRepository(database.shiftConfigDao())
        runBlocking { database.shiftConfigDao().insertOrUpdate(original) }
    }

    @After fun tearDown() { database.close() }

    @Test fun `history and notes survive closing and reopening the database`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "shift-history-persistence.db"
        context.deleteDatabase(name)
        fun open() = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        val note = DayNote("before-transfer", "2026-04-01", "Nota del rol anterior")
        val expected = original.copy(changes = listOf(
            ShiftChange("2026-07-15", ShiftPattern(8, 8, "2026-07-15", ReferenceType.WORK)),
            ShiftChange("2027-01-04", ShiftPattern(6, 4, "2027-01-04", ReferenceType.FREE))
        ))
        val first = open()
        try {
            first.shiftConfigDao().insertOrUpdate(original)
            first.dayNoteDao().save(note)
            val writer = ShiftRepository(first.shiftConfigDao())
            writer.savePattern(8, 8, "2026-07-15", ReferenceType.WORK, effectiveFrom = "2026-07-15")
            writer.savePattern(6, 4, "2027-01-04", ReferenceType.FREE, effectiveFrom = "2027-01-04")
        } finally { first.close() }
        val reopened = open()
        try {
            assertEquals(expected, reopened.shiftConfigDao().getShiftConfigSuspended())
            assertEquals(note, reopened.dayNoteDao().find(note.id))
        } finally { reopened.close(); context.deleteDatabase(name) }
    }

    @Test fun `inserting an earlier change retains the base and all later changes`() = runBlocking {
        val late = ShiftChange("2026-10-01", ShiftPattern(6, 4, "2026-10-01", ReferenceType.FREE))
        val early = ShiftChange("2026-07-15", ShiftPattern(8, 8, "2026-07-15", ReferenceType.WORK))
        repository.savePattern(6, 4, "2026-10-01", ReferenceType.FREE, effectiveFrom = late.effectiveFrom)
        val saved = repository.savePattern(8, 8, "2026-07-15", ReferenceType.WORK, effectiveFrom = early.effectiveFrom)
        assertEquals(original.copy(changes = listOf(early, late)), saved)
        assertEquals(saved, database.shiftConfigDao().getShiftConfigSuspended())
    }

    @Test fun `saving again at the same date replaces that change without duplicating it`() = runBlocking {
        repository.savePattern(8, 8, "2026-07-15", ReferenceType.WORK, effectiveFrom = "2026-07-15")
        repository.savePattern(6, 4, "2026-10-01", ReferenceType.FREE, effectiveFrom = "2026-10-01")
        val saved = repository.savePattern(5, 3, "2026-07-16", ReferenceType.WORK, effectiveFrom = "2026-07-15")
        assertEquals(original.copy(changes = listOf(
            ShiftChange("2026-07-15", ShiftPattern(5, 3, "2026-07-16", ReferenceType.WORK)),
            ShiftChange("2026-10-01", ShiftPattern(6, 4, "2026-10-01", ReferenceType.FREE))
        )), saved)
    }

    @Test fun `corrections affect only the chosen base or historical segment`() = runBlocking {
        repository.savePattern(8, 8, "2026-07-15", ReferenceType.WORK, effectiveFrom = "2026-07-15")
        repository.savePattern(6, 4, "2026-10-01", ReferenceType.FREE, effectiveFrom = "2026-10-01")
        val baseCorrection = repository.savePattern(7, 7, "2026-01-02", ReferenceType.WORK)
        assertEquals(7, baseCorrection.workDays)
        assertEquals(2, baseCorrection.changes.size)
        val saved = repository.savePattern(5, 3, "2026-07-16", ReferenceType.FREE, editingFrom = "2026-07-15")
        assertEquals(baseCorrection.copy(changes = listOf(
            ShiftChange("2026-07-15", ShiftPattern(5, 3, "2026-07-16", ReferenceType.FREE)),
            baseCorrection.changes.last()
        )), saved)
        assertEquals(saved, database.shiftConfigDao().getShiftConfigSuspended())
    }

    @Test fun `independent repositories preserve labels and both concurrent history changes`() = runBlocking {
        val other = ShiftRepository(database.shiftConfigDao())
        listOf(
            async(Dispatchers.Default) {
                repository.savePattern(8, 8, "2026-07-15", ReferenceType.WORK, effectiveFrom = "2026-07-15")
            },
            async(Dispatchers.Default) {
                other.savePattern(6, 4, "2026-10-01", ReferenceType.FREE, effectiveFrom = "2026-10-01")
            },
            async(Dispatchers.Default) { other.saveLabels("  Patrulla ", " Reposo  ") }
        ).awaitAll()
        assertEquals(original.copy(workLabel = "Patrulla", freeLabel = "Reposo", changes = listOf(
            ShiftChange("2026-07-15", ShiftPattern(8, 8, "2026-07-15", ReferenceType.WORK)),
            ShiftChange("2026-10-01", ShiftPattern(6, 4, "2026-10-01", ReferenceType.FREE))
        )), database.shiftConfigDao().getShiftConfigSuspended())
    }

    @Test fun `failed history write leaves the original configuration intact`() = runBlocking {
        val before = repository.savePattern(8, 8, "2026-07-15", ReferenceType.WORK, effectiveFrom = "2026-07-15")
        database.openHelper.writableDatabase.execSQL("""
            CREATE TRIGGER reject_history BEFORE UPDATE ON shift_config
            WHEN NEW.changes <> OLD.changes
            BEGIN SELECT RAISE(ABORT, 'Simulated history write failure'); END
        """.trimIndent())
        val failure = runCatching {
            repository.savePattern(6, 4, "2026-10-01", ReferenceType.FREE, effectiveFrom = "2026-10-01")
        }.exceptionOrNull()
        assertNotNull("La transacción debe propagar el fallo de escritura", failure)
        assertEquals(before, database.shiftConfigDao().getShiftConfigSuspended())
    }

    @Test fun `invalid effective date never writes a history change`() = runBlocking {
        for (date in listOf("not-a-date", "2026-02-30")) {
            val failure = runCatching {
                repository.savePattern(6, 4, "2026-07-15", ReferenceType.WORK, effectiveFrom = date)
            }.exceptionOrNull()
            assertNotNull("Se debe rechazar la fecha $date", failure)
            assertEquals(original, database.shiftConfigDao().getShiftConfigSuspended())
        }
    }
}
