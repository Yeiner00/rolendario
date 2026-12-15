package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.UiText
import io.github.yeiner00.rolendario.R
import android.app.Application
import android.Manifest
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.room.Room
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.repository.DayNoteRepository
import io.github.yeiner00.rolendario.data.repository.NoteReminderScheduler
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import io.github.yeiner00.rolendario.ui.viewmodel.NoteSaveState
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
class DayNoteEditorTest {
    @get:Rule val rule = createComposeRule()

    /** Hora que entrega el selector al abrirse; null equivale a cancelarlo. */
    private var nextTime: LocalTime? = null
    private val picker: TimePicker = { _, onPicked -> nextTime?.let(onPicked) }

    @Test fun `draft survives recreation and retry keeps typed text after failure`() {
        val restoration = StateRestorationTester(rule)
        val state = mutableStateOf<NoteSaveState>(NoteSaveState.Idle)
        var savedText: String? = null
        var savedTime: LocalTime? = LocalTime.NOON
        restoration.setContent { RolendarioTheme {
            DayNoteEditor(LocalDate.of(2020, 1, 2), null, "", null, state.value,
                { text, time, _ -> savedText = text; savedTime = time.rules.firstOrNull()?.time }, {}, {}, pickTime = picker)
        } }
        rule.onNodeWithTag("note_save").assertIsNotEnabled()
        rule.onNodeWithTag("note_text").performTextInput("Lavamos la lancha")
        restoration.emulateSavedInstanceStateRestore()
        rule.onNodeWithTag("note_text").assertTextContains("Lavamos la lancha")
        rule.runOnIdle { state.value = NoteSaveState.Error(UiText(R.string.note_save_failed)) }
        rule.onNodeWithTag("note_error").assertTextContains("No se pudo guardar", substring = true)
        rule.onNodeWithTag("note_save").performClick()
        assertEquals("Lavamos la lancha", savedText)
        assertNull(savedTime)
    }

    @Test fun `past reminder is rejected while saving as plain note remains available`() {
        var calls = 0
        var savedTime: LocalTime? = LocalTime.NOON
        rule.setContent { RolendarioTheme {
            DayNoteEditor(LocalDate.of(2020, 1, 2), null, "Patrullaje", null,
                NoteSaveState.Idle, { _, time, _ -> calls++; savedTime = time.rules.firstOrNull()?.time }, {}, {}, pickTime = picker)
        } }
        rule.onNodeWithText("Avisar").assertDoesNotExist()
        // En días pasados no aparece nada de recordatorios.
        rule.onNodeWithTag("add_alert").assertDoesNotExist()
        rule.onNodeWithTag("alert_0").assertDoesNotExist()
        rule.onNodeWithTag("note_save").performClick()
        assertEquals(1, calls)
        assertNull(savedTime)
    }

    @Test
    fun `future note uses the hour selected in the time picker`() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        var savedTime: LocalTime? = null
        rule.setContent { RolendarioTheme {
            DayNoteEditor(LocalDate.now().plusDays(2), null, "Revisar motor", null,
                NoteSaveState.Idle, { _, time, _ -> savedTime = time.rules.firstOrNull()?.time }, {}, {}, pickTime = picker)
        } }
        nextTime = LocalTime.of(14, 35)
        rule.onNodeWithTag("add_alert").performClick()
        rule.onNodeWithTag("preset_today").performClick()
        rule.onNodeWithText("14:35", substring = true).assertExists()
        rule.onNodeWithTag("note_save").performClick()
        assertEquals(LocalTime.of(14, 35), savedTime)
    }

    @Test fun `existing note becomes a reminder after choosing a time and stays a note if cancelled`() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        var savedTime: LocalTime? = LocalTime.MIDNIGHT
        rule.setContent { RolendarioTheme {
            DayNoteEditor(LocalDate.now().plusDays(2), "existing", "Revisar motor", null,
                NoteSaveState.Idle, { _, time, _ -> savedTime = time.rules.firstOrNull()?.time }, {}, {}, pickTime = picker)
        } }
        // Sin hora elegida: el selector se cerró sin confirmar.
        rule.onNodeWithTag("add_alert").performClick()
        rule.onNodeWithTag("preset_today").performClick()
        rule.onNodeWithText("Avisar").assertIsDisplayed()
        rule.onNodeWithTag("alert_0").assertDoesNotExist()

        nextTime = LocalTime.of(9, 15)
        rule.onNodeWithTag("add_alert").performClick()
        rule.onNodeWithTag("preset_today").performClick()
        rule.onNodeWithTag("alert_0").assertExists()
        rule.onNodeWithText("09:15", substring = true).assertExists()
        rule.onNodeWithTag("note_save").performClick()
        assertEquals(LocalTime.of(9, 15), savedTime)
    }

    @Test fun `yearly option appears only with a reminder and is saved`() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        var saved: Pair<LocalTime?, Boolean>? = null
        rule.setContent { RolendarioTheme {
            DayNoteEditor(LocalDate.now().plusDays(3), null, "Cumpleaños", null,
                NoteSaveState.Idle, { _, time, yearly -> saved = time.rules.firstOrNull()?.time to yearly }, {}, {}, pickTime = picker)
        } }
        rule.onNodeWithTag("note_yearly").assertDoesNotExist()
        nextTime = LocalTime.of(8, 0)
        rule.onNodeWithTag("add_alert").performClick()
        rule.onNodeWithTag("preset_today").performClick()
        rule.onNodeWithTag("note_yearly").assertIsNotSelected().performClick()
        rule.onNodeWithTag("note_yearly").assertIsSelected()
        rule.onNodeWithTag("note_save").performClick()
        assertEquals(LocalTime.of(8, 0) to true, saved)
    }

    @Test fun `yearly reminder from a past year keeps its controls`() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        var saved: Pair<LocalTime?, Boolean>? = null
        rule.setContent { RolendarioTheme {
            DayNoteEditor(LocalDate.now().minusYears(1), "y", "Aniversario", "08:00",
                NoteSaveState.Idle, { _, time, yearly -> saved = time.rules.firstOrNull()?.time to yearly }, {}, {}, initialYearly = true, pickTime = picker)
        } }
        rule.onNodeWithTag("alert_0").assertExists()
        rule.onNodeWithTag("note_yearly").assertIsSelected()
        rule.onNodeWithTag("note_save").performClick()
        assertEquals(LocalTime.of(8, 0) to true, saved)
    }

    @Test fun `today offers reminders but rejects a time that has already passed`() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        var calls = 0
        rule.setContent { RolendarioTheme {
            DayNoteEditor(LocalDate.now(), null, "Revisión", null,
                NoteSaveState.Idle, { _, _, _ -> calls++ }, {}, {}, pickTime = picker)
        } }
        nextTime = LocalTime.of(0, 0)
        rule.onNodeWithTag("add_alert").performClick()
        rule.onNodeWithTag("preset_today").assertDoesNotExist()
        rule.onNodeWithTag("alert_error").assertTextContains("Elige una hora futura para el aviso.")
        rule.onNodeWithTag("alert_0").assertDoesNotExist()
        assertEquals(0, calls)
    }

    @Test fun `reminder whose day passed hides its controls and stays a reminder`() {
        val date = LocalDate.now().plusDays(1)
        val today = mutableStateOf(date)
        val restoration = StateRestorationTester(rule)
        var savedTime: LocalTime? = LocalTime.NOON
        restoration.setContent { RolendarioTheme {
            DayNoteEditor(date, "existing", "Patrullaje", "23:59",
                NoteSaveState.Idle, { _, time, _ -> savedTime = time.rules.firstOrNull()?.time }, {}, {}, today = today.value, pickTime = picker)
        } }
        rule.onNodeWithTag("alert_0").assertExists()
        restoration.emulateSavedInstanceStateRestore()
        rule.runOnIdle { today.value = date.plusDays(1) }
        rule.onNodeWithText("Avisar").assertDoesNotExist()
        // Sin controles de aviso, pero al guardar conserva su hora: sigue siendo recordatorio.
        rule.onNodeWithTag("add_alert").assertDoesNotExist()
        rule.onNodeWithTag("alert_0").assertDoesNotExist()
        rule.onNodeWithTag("note_save").performClick()
        assertEquals(LocalTime.of(23, 59), savedTime)
    }

    @Test fun oneActionOffersValidTimesAndEditableCards() {
        rule.setContent { RolendarioTheme {
            DayNoteEditor(LocalDate.now().plusDays(3), null, "Curso", null,
                NoteSaveState.Idle, { _, _, _ -> }, {}, {}, pickTime = picker)
        } }
        rule.onNodeWithText("Anticipar").assertDoesNotExist()
        rule.onNodeWithText("Recordar").assertDoesNotExist()
        rule.onNodeWithText("Avisar").performClick()
        rule.onNodeWithTag("preset_60").assertDoesNotExist()
        rule.onNodeWithTag("preset_custom").assertIsEnabled()
        nextTime = LocalTime.of(18, 20)
        rule.onNodeWithTag("preset_day").assertIsEnabled().performClick()
        rule.onNodeWithText("Un día antes").assertExists()
        rule.onNodeWithText("18:20", substring = true).assertExists()
        rule.onNodeWithText("Permitir avisos exactos").assertDoesNotExist()
        nextTime = LocalTime.of(17, 25)
        rule.onNodeWithText("Un día antes").performClick()
        rule.onNodeWithText("17:25", substring = true).assertExists()
        rule.onNodeWithText("Agregar otro aviso").performScrollTo().performClick()
        nextTime = LocalTime.of(8, 15)
        rule.onNodeWithTag("preset_today").performClick()
        rule.onNodeWithTag("alert_1").assertExists()
        rule.onNodeWithTag("remove_alert_0").performScrollTo().performClick()
        rule.onNodeWithText("08:15", substring = true).assertExists()
        rule.onNodeWithTag("remove_alert_0").performScrollTo().performClick()
        rule.onNodeWithText("Avisar").assertExists()
    }

    @Test fun tomorrowOffersOnlySameDayOrPreviousDayAndAlwaysAsksForTime() {
        rule.setContent { RolendarioTheme {
            DayNoteEditor(LocalDate.now().plusDays(1), null, "Curso", null,
                NoteSaveState.Idle, { _, _, _ -> }, {}, {}, pickTime = picker)
        } }
        rule.onNodeWithText("Avisar").performClick()
        rule.onNodeWithTag("preset_custom").assertDoesNotExist()
        rule.onNodeWithTag("preset_60").assertDoesNotExist()
        rule.onNodeWithTag("preset_today").assertIsEnabled()
        if (LocalTime.now() < LocalTime.of(23, 59)) {
            rule.onNodeWithTag("preset_day").performClick()
            // Cancelar el reloj no agrega un aviso a una hora predeterminada.
            rule.onNodeWithTag("alert_0").assertDoesNotExist()
        }
    }

    @Test fun customDateIsBoundedByTodayAndEventThenAsksForTime() {
        val today = LocalDate.now()
        val date = today.plusDays(12)
        val zone = java.time.ZoneId.systemDefault()
        nextTime = LocalTime.of(15, 45)
        rule.setContent { RolendarioTheme {
            DayNoteEditor(date, null, "Curso", null, NoteSaveState.Idle, { _, _, _ -> }, {}, {}, pickTime = picker)
        } }
        rule.onNodeWithText("Avisar").performClick()
        rule.onNodeWithTag("preset_custom").performClick()
        rule.runOnIdle {
            val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog() as android.app.DatePickerDialog
            assertEquals(today.atStartOfDay(zone).toInstant().toEpochMilli(), dialog.datePicker.minDate)
            assertEquals(date.atStartOfDay(zone).toInstant().toEpochMilli(), dialog.datePicker.maxDate)
            val chosen = date.minusDays(5)
            dialog.updateDate(chosen.year, chosen.monthValue - 1, chosen.dayOfMonth)
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick()
        }
        rule.onNodeWithText("5 días antes").assertExists()
        rule.onNodeWithText("15:45", substring = true).assertExists()
    }

    @Test fun `pending write blocks duplicate submit and delete requires confirmation`() {
        val state = mutableStateOf<NoteSaveState>(NoteSaveState.Saving)
        var deleted = false
        rule.setContent { RolendarioTheme {
            DayNoteEditor(LocalDate.of(2020, 1, 2), "existing", "Mantenimiento", null,
                state.value, { _, _, _ -> fail("duplicate write") }, { deleted = true }, {}, pickTime = picker)
        } }
        rule.onNodeWithTag("note_save").assertIsNotEnabled()
        rule.onNodeWithTag("note_text").assertIsNotEnabled()
        rule.runOnIdle { state.value = NoteSaveState.Idle }
        rule.onNodeWithTag("note_delete").assertTextEquals("Eliminar").performClick()
        assertFalse(deleted)
        rule.onNodeWithTag("note_delete_confirm").performClick()
        assertTrue(deleted)
    }

    @Test fun `calendar add save switch date edit and delete reach real Room storage`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val repository = DayNoteRepository(db, object : NoteReminderScheduler {
            override fun schedule(note: DayNote) = Unit
            override fun cancel(id: String) = Unit
        })
        val vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()),
            app.getSharedPreferences("notes-test", 0), noteRepository = repository, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        val date = LocalDate.of(2026, 5, 19)
        vm.selectMonth(YearMonth.from(date)); vm.selectDate(date)
        try {
            rule.setContent { RolendarioTheme { MainScreen(vm) } }
            rule.onNodeWithTag("add_day_note").performClick()
            // Catálogo vacío: el + abre el apunte directo, sin menú.
            rule.onNodeWithTag("note_text").performTextInput("Mantenimiento")
            rule.onNodeWithTag("note_save").performClick()
            rule.waitUntil(10000) { vm.notes.save.value == NoteSaveState.Success ||
                rule.onAllNodesWithTag("note_text").fetchSemanticsNodes().isEmpty() }
            rule.waitUntil(10000) { rule.onAllNodesWithText("Mantenimiento").fetchSemanticsNodes().isNotEmpty() }
            rule.waitUntil(10000) { rule.onAllNodesWithTag("note_marker", useUnmergedTree = true).fetchSemanticsNodes().size == 1 }
            val note = runBlocking { repository.observeWindow(date, date).first().single() }
            rule.runOnIdle { vm.selectDate(date.plusDays(1)) }
            rule.onNodeWithText("Mantenimiento").assertDoesNotExist()
            rule.runOnIdle { vm.selectDate(date) }
            rule.waitUntil(10000) { rule.onAllNodesWithTag("note_${note.id}").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithTag("note_${note.id}").performClick()
            rule.onNodeWithTag("note_text").assertTextContains("Mantenimiento")
            rule.onNodeWithTag("note_text").performTextReplacement("Mantenimiento del motor")
            rule.onNodeWithTag("note_text").assertTextContains("Mantenimiento del motor")
            rule.onNodeWithTag("note_save").performClick()
            rule.waitUntil(10000) { rule.onAllNodesWithTag("note_text").fetchSemanticsNodes().isEmpty() }
            assertEquals("Mantenimiento del motor", runBlocking { db.dayNoteDao().find(note.id)!!.text })
            rule.onNodeWithTag("note_${note.id}").performClick()
            rule.onNodeWithTag("note_delete").assertTextEquals("Eliminar").performClick()
            rule.onNodeWithTag("note_delete_confirm").performClick()
            rule.waitUntil(10000) { runBlocking { db.dayNoteDao().find(note.id) == null } || vm.notes.save.value is NoteSaveState.Error }
            assertNull("Delete state: ${vm.notes.save.value}", runBlocking { db.dayNoteDao().find(note.id) })
            rule.waitUntil(10000) { rule.onAllNodesWithTag("note_marker", useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
        } finally { vm.viewModelScope.cancel(); db.close() }
    }

    @Test fun `incoming reminder keeps the draft and saves it on its original date`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val repository = DayNoteRepository(db, object : NoteReminderScheduler {
            override fun schedule(note: DayNote) = Unit
            override fun cancel(id: String) = Unit
        })
        val vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()),
            app.getSharedPreferences("notification-keeps-draft", 0), noteRepository = repository,
            savedStateHandle = androidx.lifecycle.SavedStateHandle())
        val originalDate = LocalDate.of(2020, 1, 2)
        val requestedDate = originalDate.plusMonths(1)
        vm.selectMonth(YearMonth.from(originalDate)); vm.selectDate(originalDate)
        try {
            rule.setContent { RolendarioTheme { MainScreen(vm) } }
            rule.onNodeWithTag("add_day_note").performClick()
            // Catálogo vacío: el + abre el apunte directo, sin menú.
            rule.onNodeWithTag("note_text").performTextInput("Borrador conservado")
            rule.runOnIdle { vm.openNoteDate(requestedDate) }
            rule.onNodeWithTag("note_text").assertTextContains("Borrador conservado")
            rule.onNodeWithText("Cancelar", substring = false).performClick()
            rule.onNodeWithText("¿Descartar los cambios?").assertIsDisplayed()
            rule.onNodeWithText("Seguir editando").performClick()
            rule.onNodeWithTag("note_save").performClick()
            rule.waitUntil(10000) { rule.onAllNodesWithTag("note_text").fetchSemanticsNodes().isEmpty() }
            assertEquals("Borrador conservado", runBlocking { repository.observeWindow(originalDate, originalDate).first().single().text })
            assertTrue(runBlocking { repository.observeWindow(requestedDate, requestedDate).first().isEmpty() })
            assertEquals(requestedDate, vm.selectedDate.value)
        } finally {
            vm.viewModelScope.cancel()
            db.close()
        }
    }
}
