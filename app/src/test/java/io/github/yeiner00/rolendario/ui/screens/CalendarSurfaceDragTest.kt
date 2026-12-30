package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import androidx.room.Room
import io.github.yeiner00.rolendario.data.repository.DayNoteRepository
import io.github.yeiner00.rolendario.notifications.DayNoteReminders
import org.junit.After
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
class CalendarSurfaceDragTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var vm: MainViewModel
    private val date = LocalDate.of(2026, 9, 16)

    private lateinit var database: AppDatabase

    @After fun closeDatabase() {
        // Un cambio de mes puede dejar pendiente la suscripción a la ventana de notas.
        if (::vm.isInitialized) vm.viewModelScope.cancel()
        if (::database.isInitialized) database.close()
    }

    private fun show(initial: DayPanelAnchor, withNotes: Boolean = false) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        // Aislar las notas de cada gesto y abrir Room antes de iniciar la composición.
        database = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        runBlocking {
            val dao = database.dayNoteDao()
            assertTrue(dao.pendingReminders().isEmpty())
            if (withNotes) repeat(30) { index ->
                dao.save(
                    DayNote("surface_$index", date.toString(), "Nota $index para probar el desplazamiento."))
            }
        }
        vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()),
            app.getSharedPreferences("surface_drag", 0),
            noteRepository = DayNoteRepository(database, DayNoteReminders(app)),
            clockProvider = { Clock.fixed(Instant.parse("2026-09-16T12:00:00Z"), ZoneOffset.UTC) },
            savedStateHandle = SavedStateHandle()).apply { rememberPanelAnchor(initial) }
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        // Room emite fuera del reloj de Compose. Procesar también la cola principal
        // de Robolectric para que el StateFlow reciba el resultado antes del gesto.
        rule.waitUntil(20_000) {
            rule.waitForIdle()
            !vm.notes.window.value.forDate(date).loading
        }
        val loaded = vm.notes.window.value.forDate(date)
        assertFalse(loaded.error)
        assertEquals(if (withNotes) 30 else 0, loaded.notes.size)
    }

    private fun day(number: Int) = rule.onNode(hasContentDescription("Día $number, septiembre de 2026,", substring = true))

    @Test fun `hidden detail opens from calendar before release and closes from calendar`() {
        show(DayPanelAnchor.Hidden)
        val grid = rule.onNodeWithTag("calendar_grid")
        grid.performTouchInput {
            down(Offset(centerX, height * .65f))
            moveBy(Offset(0f, -100f), 600)
        }
        rule.waitForIdle()
        assertEquals(DayPanelAnchor.Hidden, vm.restoredPanelAnchor)
        rule.onNodeWithTag("day_detail_panel").assertIsDisplayed()
        grid.performTouchInput {
            moveBy(Offset(0f, -140f), 600)
            advanceEventTime(200)
            up()
        }
        rule.waitForIdle()
        assertEquals(DayPanelAnchor.Normal, vm.restoredPanelAnchor)
        assertEquals(date, vm.selectedDate.value)
        grid.performTouchInput {
            down(center)
            moveBy(Offset(0f, 310f), 800)
            advanceEventTime(200)
            up()
        }
        rule.waitForIdle()
        assertEquals(DayPanelAnchor.Hidden, vm.restoredPanelAnchor)
        rule.onNodeWithTag("day_detail_panel").assertDoesNotExist()
        assertEquals(date, vm.selectedDate.value)
    }

    @Test fun `date taps and horizontal month gestures preserve the hidden panel`() {
        show(DayPanelAnchor.Hidden)
        day(17).performTouchInput { click() }
        assertEquals(date.plusDays(1), vm.selectedDate.value)
        assertEquals(DayPanelAnchor.Hidden, vm.restoredPanelAnchor)
        rule.onNodeWithTag("month_pager").performTouchInput {
            swipe(Offset(width * .85f, height * .5f), Offset(width * .15f, height * .55f), 600)
        }
        rule.waitForIdle()
        assertEquals(YearMonth.of(2026, 10), vm.currentMonth.value)
        assertEquals(DayPanelAnchor.Hidden, vm.restoredPanelAnchor)
        rule.onNodeWithTag("day_detail_panel").assertDoesNotExist()
    }

    @Test fun `vertical diagonal from a date expands detail and reverse gesture restores month`() {
        show(DayPanelAnchor.Normal)
        day(16).performTouchInput {
            down(center)
            moveBy(Offset(20f, -300f), 800)
            advanceEventTime(200)
            up()
        }
        rule.waitForIdle()
        assertEquals(DayPanelAnchor.Expanded, vm.restoredPanelAnchor)
        assertEquals(YearMonth.of(2026, 9), vm.currentMonth.value)
        assertEquals(date, vm.selectedDate.value)
        day(1).assertIsNotDisplayed()
        // Al máximo, el calendario está en modo semana.
        rule.onNodeWithTag("week_pager").performTouchInput {
            down(center)
            moveBy(Offset(-20f, 600f), 1000)
            advanceEventTime(200)
            up()
        }
        rule.waitForIdle()
        assertEquals(DayPanelAnchor.Hidden, vm.restoredPanelAnchor)
        day(1).assertIsDisplayed()
    }

    @Test fun `notes scroll first and transfer downward drag to panel only at list start`() {
        show(DayPanelAnchor.Expanded, withNotes = true)
        val body = rule.onNodeWithTag("day_notes_content")
        body.performTouchInput { swipeUp(durationMillis = 900) }
        rule.waitForIdle()
        val range = body.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("Notes must have scrolled", range.value() > 0f)
        val panelHeight = rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
        body.performTouchInput {
            down(center)
            moveBy(Offset(0f, 40f), 600)
            advanceEventTime(200)
            up()
        }
        rule.waitForIdle()
        assertTrue(range.value() > 0f)
        assertEquals(panelHeight, rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height, .1f)
        body.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -range.value()) }
        body.performTouchInput { swipeDown(durationMillis = 900) }
        rule.waitForIdle()
        assertNotEquals(DayPanelAnchor.Expanded, vm.restoredPanelAnchor)
    }

    /** Baja el panel abierto desde sus marcas y cuenta los cuadros que tarda en seguir al soltarlo. */
    private fun framesUntilPanelFollows(stepPx: Float, pauseMillis: Long): Int {
        show(DayPanelAnchor.Expanded, withNotes = true)
        fun top() = rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().positionInRoot.y
        val content = rule.onNodeWithTag("day_notes_content").fetchSemanticsNode().boundsInRoot
        val start = Offset(150f, content.top + 40f)
        rule.onRoot().performTouchInput { down(start) }
        val steps = (300f / stepPx).toInt()
        for (i in 1..steps) rule.onRoot().performTouchInput { moveTo(start + Offset(0f, i * stepPx), 16) }
        rule.waitForIdle()
        val released = top()
        rule.mainClock.autoAdvance = false
        rule.onRoot().performTouchInput { if (pauseMillis > 0) advanceEventTime(pauseMillis); up() }
        var frames = 0
        while (top() == released && frames < 60) { rule.mainClock.advanceTimeByFrame(); frames++ }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(DayPanelAnchor.Normal, vm.restoredPanelAnchor)
        return frames
    }

    @Test fun `panel lowered from its entries keeps moving after a resting release`() =
        framesUntilPanelFollows(8f, 120).let { assertTrue("$it cuadros quieto", it <= 3) }

    @Test fun `panel lowered from its entries keeps moving after a slow release`() =
        framesUntilPanelFollows(1f, 0).let { assertTrue("$it cuadros quieto", it <= 3) }

    @Test fun `panel lowered from its entries keeps moving after a quick release`() =
        framesUntilPanelFollows(20f, 0).let { assertTrue("$it cuadros quieto", it <= 3) }
}
