package io.github.yeiner00.rolendario.ui.viewmodel

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import java.time.LocalDate
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** El aviso abre su día aunque la actividad se recree, sin renavegar en una rotación. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReminderIntentTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val models = mutableListOf<MainViewModel>()
    private val christmas = LocalDate.parse("2026-12-24")
    private val other = LocalDate.parse("2026-12-01")

    @After fun tearDown() { models.forEach { it.viewModelScope.cancel() } }

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) =
        MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), app.getSharedPreferences("reminder-intent", 0),
            savedStateHandle = handle).also(models::add)

    @Test fun `a new reminder intent navigates to its date`() {
        val vm = viewModel()
        vm.openNoteFromIntent("rolendario://day/n1#2026-12-24", christmas, isRecreation = false)
        assertEquals(christmas, vm.selectedDate.value)
        assertEquals(christmas, vm.noteOpenRequest.value)
    }

    @Test fun `recreating with the same intent does not navigate again`() {
        val handle = SavedStateHandle()
        val vm = viewModel(handle)
        vm.openNoteFromIntent("rolendario://day/n1#2026-12-24", christmas, isRecreation = false)
        val sequence = vm.noteOpenSequence.value
        vm.selectDate(other)
        // Tras una rotación el ViewModel sigue vivo; tras morir el proceso, uno nuevo con el mismo estado.
        listOf(vm, viewModel(handle)).forEach { model ->
            model.openNoteFromIntent("rolendario://day/n1#2026-12-24", christmas, isRecreation = true)
            assertEquals(sequence, model.noteOpenSequence.value)
        }
        assertEquals(other, vm.selectedDate.value)
    }

    @Test fun `a reminder opens its day when the activity comes back with saved state`() {
        val handle = SavedStateHandle()
        viewModel(handle).selectDate(other)
        // El proceso murió con otro día abierto; tocar el aviso recrea la actividad con Bundle.
        val restored = viewModel(handle)
        restored.openNoteFromIntent("rolendario://day/n2#2026-12-24", christmas, isRecreation = true)
        assertEquals(christmas, restored.selectedDate.value)
        assertEquals(1, restored.noteOpenSequence.value)
    }

    @Test fun `the same yearly note opens again on its next date`() {
        val vm = viewModel()
        vm.openNoteFromIntent("rolendario://day/n1#2026-12-24", christmas, isRecreation = false)
        val nextYear = christmas.plusYears(1)
        vm.openNoteFromIntent("rolendario://day/n1#2027-12-24", nextYear, isRecreation = true)
        assertEquals(nextYear, vm.selectedDate.value)
    }

    @Test fun `a new tap on the same notification always navigates`() {
        val vm = viewModel()
        vm.openNoteFromIntent("rolendario://day/n1#2026-12-24", christmas, isRecreation = false)
        vm.selectDate(other)
        vm.openNoteFromIntent("rolendario://day/n1#2026-12-24", christmas, isRecreation = false)
        assertEquals(christmas, vm.selectedDate.value)
        assertEquals(2, vm.noteOpenSequence.value)
    }
}
