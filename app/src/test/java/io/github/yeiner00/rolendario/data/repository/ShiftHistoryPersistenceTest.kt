package io.github.yeiner00.rolendario.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.dao.ShiftConfigDao
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShiftHistoryPersistenceTest {
    private lateinit var database: AppDatabase
    private lateinit var repository: ShiftRepository
    private var pausedWrite: PausedSqlWrite? = null
    private val original = ShiftConfig(
        workDays = 8, freeDays = 8, referenceDate = "2026-01-01",
        referenceType = ReferenceType.WORK, workLabel = "Guardia", freeLabel = "Descanso"
    )

    @Before fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java
        ).setQueryCallback({ sql, _ -> pausedWrite?.onQuery(sql) },
            java.util.concurrent.Executor { it.run() }).build()
        repository = ShiftRepository(database.shiftConfigDao())
        runBlocking { database.shiftConfigDao().insertIfAbsent(original) }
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
            first.shiftConfigDao().insertIfAbsent(original)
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

    @Test fun `deleting one change keeps the base, the labels and every other change`() = runBlocking {
        repository.savePattern(8, 8, "2026-07-15", ReferenceType.WORK, effectiveFrom = "2026-07-15")
        repository.savePattern(6, 4, "2026-10-01", ReferenceType.WORK, effectiveFrom = "2026-10-01")
        repository.savePattern(4, 4, "2027-01-04", ReferenceType.WORK, effectiveFrom = "2027-01-04")
        val saved = repository.deleteChange(" 2026-10-01 ")
        assertEquals(original.copy(changes = listOf(
            ShiftChange("2026-07-15", ShiftPattern(8, 8, "2026-07-15", ReferenceType.WORK)),
            ShiftChange("2027-01-04", ShiftPattern(4, 4, "2027-01-04", ReferenceType.WORK))
        )), saved)
        assertEquals(saved, database.shiftConfigDao().getShiftConfigSuspended())
        assertEquals(saved, repository.deleteChange("2026-12-25"))
    }

    @Test fun `inserting an earlier change retains the base and supersedes later changes`() = runBlocking {
        val late = ShiftChange("2026-10-01", ShiftPattern(6, 4, "2026-10-01", ReferenceType.FREE))
        val early = ShiftChange("2026-07-15", ShiftPattern(8, 8, "2026-07-15", ReferenceType.WORK))
        repository.savePattern(6, 4, "2026-10-01", ReferenceType.FREE, effectiveFrom = late.effectiveFrom)
        val saved = repository.savePattern(8, 8, "2026-07-15", ReferenceType.WORK, effectiveFrom = early.effectiveFrom)
        assertEquals(original.copy(changes = listOf(early)), saved)
        assertEquals(saved, database.shiftConfigDao().getShiftConfigSuspended())
    }

    @Test fun `saving again at the same date replaces that change without duplicating it`() = runBlocking {
        repository.savePattern(8, 8, "2026-07-15", ReferenceType.WORK, effectiveFrom = "2026-07-15")
        repository.savePattern(6, 4, "2026-10-01", ReferenceType.FREE, effectiveFrom = "2026-10-01")
        val saved = repository.savePattern(5, 3, "2026-07-16", ReferenceType.WORK, effectiveFrom = "2026-07-15")
        assertEquals(original.copy(changes = listOf(
            ShiftChange("2026-07-15", ShiftPattern(5, 3, "2026-07-16", ReferenceType.WORK))
        )), saved)
    }

    @Test fun `normal save clears history while retaining labels and notes`() = runBlocking {
        repository.savePattern(8, 8, "2026-07-15", ReferenceType.WORK, effectiveFrom = "2026-07-15")
        repository.savePattern(6, 4, "2026-10-01", ReferenceType.FREE, effectiveFrom = "2026-10-01")
        val note = DayNote("keep-note", "2026-07-16", "Nota conservada")
        database.dayNoteDao().save(note)
        val baseCorrection = repository.savePattern(7, 7, "2026-01-02", ReferenceType.WORK)
        assertEquals(7, baseCorrection.workDays)
        assertEquals(emptyList<ShiftChange>(), baseCorrection.changes)
        assertEquals(original.workLabel, baseCorrection.workLabel)
        assertEquals(original.freeLabel, baseCorrection.freeLabel)
        assertEquals(note, database.dayNoteDao().find(note.id))
        assertEquals(baseCorrection, database.shiftConfigDao().getShiftConfigSuspended())
    }

    @Test fun `november correction and global reset survive database reopening`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "november-role-reset.db"
        context.deleteDatabase(name)
        fun open() = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        val base = original.copy(referenceDate = "2026-11-03")
        val days = List(24) { LocalDate.of(2026, 11, 3).plusDays(it.toLong()) }
        val expected = List(8) { true } + List(8) { false } + List(8) { true }
        val first = open()
        try {
            first.shiftConfigDao().insertIfAbsent(base)
            val writer = ShiftRepository(first.shiftConfigDao())
            writer.savePattern(8, 8, "2026-11-07", ReferenceType.WORK, "2026-11-07")
            writer.savePattern(8, 8, "2026-11-03", ReferenceType.WORK, "2026-11-03")
        } finally { first.close() }
        val second = open()
        try {
            val saved = checkNotNull(second.shiftConfigDao().getShiftConfigSuspended())
            assertEquals(listOf("2026-11-03"), saved.changes.map { it.effectiveFrom })
            assertEquals(expected, ShiftCalculator.calculateGridIsWork(days, saved))
            val writer = ShiftRepository(second.shiftConfigDao())
            writer.savePattern(8, 8, "2026-11-07", ReferenceType.WORK, "2026-11-07")
            writer.savePattern(8, 8, "2026-11-03", ReferenceType.WORK)
        } finally { second.close() }
        val third = open()
        try {
            val saved = checkNotNull(third.shiftConfigDao().getShiftConfigSuspended())
            assertEquals(base, saved)
            assertEquals(expected, ShiftCalculator.calculateGridIsWork(days, saved))
        } finally { third.close(); context.deleteDatabase(name) }
    }

    @Test fun `independent repositories serialize changes and preserve concurrent labels`() = runBlocking {
        val actual = database.shiftConfigDao()
        val octoberStarted = CompletableDeferred<Unit>()
        val labelsStarted = CompletableDeferred<Unit>()
        val other = ShiftRepository(object : ShiftConfigDao by actual {
            override suspend fun saveTimelinePattern(work: Int, free: Int, date: String, type: ReferenceType,
                                                     effectiveFrom: String?): ShiftConfig {
                octoberStarted.complete(Unit)
                return actual.saveTimelinePattern(work, free, date, type, effectiveFrom)
            }
            override suspend fun saveLabels(workLabel: String, freeLabel: String): ShiftConfig {
                labelsStarted.complete(Unit)
                return actual.saveLabels(workLabel, freeLabel)
            }
        })
        val pause = PausedSqlWrite("UPDATE shift_config SET workDays")
        pausedWrite = pause
        val july = async(Dispatchers.Default) {
            repository.savePattern(8, 8, "2026-07-15", ReferenceType.WORK, effectiveFrom = "2026-07-15")
        }
        try {
            pause.awaitReached()
            val october = async(Dispatchers.Default) {
                other.savePattern(6, 4, "2026-10-01", ReferenceType.FREE, effectiveFrom = "2026-10-01")
            }
            val labels = async(Dispatchers.Default) { other.saveLabels("  Patrulla ", " Reposo  ") }
            try {
                withTimeout(5_000) { octoberStarted.await(); labelsStarted.await() }
                assertFalse(july.isCompleted)
                assertFalse(october.isCompleted)
                assertFalse(labels.isCompleted)
            } finally { pause.close() }
            october.await()
            labels.await()
        } finally { pause.close() }
        july.await()
        val saved = checkNotNull(database.shiftConfigDao().getShiftConfigSuspended())
        assertEquals(original.copy(workLabel = "Patrulla", freeLabel = "Reposo"), saved.copy(changes = emptyList()))
        assertEquals(ShiftChange("2026-07-15", ShiftPattern(8, 8, "2026-07-15", ReferenceType.WORK)), saved.changes.first())
        assertEquals(2, saved.changes.size)
        assertEquals("2026-10-01", saved.changes.last().effectiveFrom)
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
