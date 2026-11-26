package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.repository.DayNoteRepository
import io.github.yeiner00.rolendario.data.repository.NoteReminderScheduler
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-mdpi")
class DaySelectionReadTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var db: AppDatabase
    private lateinit var repository: DayNoteRepository
    private lateinit var vm: MainViewModel
    private val reads = AtomicInteger()
    private val blockNextRead = AtomicBoolean()
    private val entered = CountDownLatch(1)
    private val release = CountDownLatch(1)
    private val date = LocalDate.of(2026, 10, 14)

    @Before fun setup() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .setQueryCallback(object : androidx.room.RoomDatabase.QueryCallback {
                override fun onQuery(sqlQuery: String, bindArgs: List<Any?>) {
                    if (sqlQuery.startsWith("SELECT * FROM day_notes WHERE date >=")) {
                        reads.incrementAndGet()
                        if (blockNextRead.compareAndSet(true, false)) {
                            entered.countDown()
                            check(release.await(10, TimeUnit.SECONDS))
                        }
                    }
                }
            }, Executor { it.run() }).build()
        repository = DayNoteRepository(db, object : NoteReminderScheduler {
            override fun schedule(note: DayNote) = Unit
            override fun cancel(id: String) = Unit
        })
        vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()),
            app.getSharedPreferences("day-selection-read", 0), noteRepository = repository,
            savedStateHandle = SavedStateHandle())
        vm.selectMonth(YearMonth.from(date))
        vm.selectDate(date)
    }

    @After fun close() { release.countDown(); db.close() }

    private fun show() {
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        awaitUpdate { !vm.notes.window.value.forDate(date).loading }
    }

    // Room y Default terminan fuera del reloj de Compose. Drenar también el
    // looper de Robolectric permite entregar esos resultados al ViewModel.
    private fun awaitUpdate(condition: () -> Boolean) {
        rule.waitUntil(10_000) {
            rule.waitForIdle()
            condition()
        }
    }

    private fun day(number: Int) = rule.onNode(hasContentDescription(
        "Día $number, octubre de 2026,", substring = true))

    @Test fun `repeated pay and ordinary day taps use the loaded window without any new SQL reads`() {
        val note = runBlocking { repository.save(date, "Detalle del catorce", null) }
        show()
        val snapshot = vm.notes.window.value
        val initialReads = reads.get()
        assertTrue("La prueba debe contar consultas reales de Room", initialReads > 0)
        repeat(4) {
            for (number in listOf(28, 14, 15, 16, 14)) {
                day(number).performClick().assertIsSelected()
                val selected = date.withDayOfMonth(number)
                val details = vm.notes.window.value.forDate(selected)
                assertFalse(details.loading)
                assertEquals(if (number == 14) listOf(note) else emptyList<DayNote>(), details.notes)
                rule.onNodeWithText("Cargando detalles…").assertDoesNotExist()
                if (number == 14) rule.onNodeWithText(note.text).assertIsDisplayed()
                else rule.onNodeWithText(note.text).assertDoesNotExist()
                if (number == 28) rule.onNodeWithTag("pay_card").assertIsDisplayed()
            }
        }
        assertSame(snapshot, vm.notes.window.value)
        assertEquals("Seleccionar fechas no debe volver a consultar Room", initialReads, reads.get())
    }

    @Test fun `adjacent month stays ready during a slow refresh and a distant date never shows stale notes`() {
        val adjacent = LocalDate.of(2026, 11, 1)
        val note = runBlocking { repository.save(adjacent, "Detalle de noviembre", null) }
        show()
        blockNextRead.set(true)
        rule.runOnIdle { vm.selectDate(adjacent) }
        awaitUpdate { entered.count == 0L }
        assertFalse(vm.notes.window.value.forDate(adjacent).loading)
        rule.onNodeWithText(note.text).assertIsDisplayed()
        rule.onNodeWithText("Cargando detalles…").assertDoesNotExist()

        // Fuera de la ventana cargada (sep–nov) y en un año con fechas de pago publicadas,
        // para que el detalle vacío no muestre el aviso de pagos pendientes.
        val distant = LocalDate.of(2026, 6, 10)
        rule.runOnIdle { vm.selectDate(distant) }
        val pending = vm.notes.window.value.forDate(distant)
        assertTrue(pending.loading)
        assertTrue(pending.notes.isEmpty())
        rule.onNodeWithText(note.text).assertDoesNotExist()
        rule.onNodeWithTag("day_empty_message").assertDoesNotExist()
        rule.onNodeWithText("Cargando detalles…").assertDoesNotExist()
        release.countDown()
        awaitUpdate { !vm.notes.window.value.forDate(distant).loading }
        assertFalse(vm.notes.window.value.forDate(distant).error)
        rule.onNodeWithTag("day_empty_message").assertIsDisplayed()
    }

    @Test fun `window observes save edit and delete for dates that are not selected`() {
        show()
        val other = date.withDayOfMonth(28)
        val note = runBlocking { repository.save(other, "Primera versión", null) }
        awaitUpdate { vm.notes.window.value.forDate(other).notes == listOf(note) }
        rule.onNodeWithText(note.text).assertDoesNotExist()
        day(28).performClick()
        rule.onNodeWithText(note.text).assertIsDisplayed()
        day(14).performClick()
        val edited = runBlocking { repository.save(other, "Versión actualizada", null, note.id) }
        awaitUpdate { vm.notes.window.value.forDate(other).notes == listOf(edited) }
        day(28).performClick()
        rule.onNodeWithText(edited.text).assertIsDisplayed()
        rule.onNodeWithText(note.text).assertDoesNotExist()
        day(14).performClick()
        runBlocking { repository.delete(edited) }
        awaitUpdate { vm.notes.window.value.forDate(other).notes.isEmpty() }
        day(28).performClick()
        rule.onNodeWithText(edited.text).assertDoesNotExist()
        rule.onNodeWithTag("pay_card").assertIsDisplayed()
    }
}
