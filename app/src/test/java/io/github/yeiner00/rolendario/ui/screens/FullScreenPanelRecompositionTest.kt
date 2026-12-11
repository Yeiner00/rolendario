package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import androidx.room.Room
import io.github.yeiner00.rolendario.RolendarioApp
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.repository.DayNoteRepository
import io.github.yeiner00.rolendario.data.repository.NoteReminderScheduler
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Arrastre del panel del día sobre la pantalla completa (calendario, leyenda y
 * panel juntos): cada cuadro solo vuelve a medir, nunca recompone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w411dp-h891dp-port")
class FullScreenPanelRecompositionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun `dragging the day panel up and down on the full screen never recomposes`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("full-screen-panel", 0)
        prefs.edit().clear().putBoolean(MainViewModel.KEY_WELCOME_DONE, true).commit()
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        val notes = DayNoteRepository(db, object : NoteReminderScheduler {
            override fun schedule(note: DayNote) = Unit
            override fun cancel(id: String) = Unit
        })
        val vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), prefs,
            noteRepository = notes, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        try {
            rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
            // Las notas llegan de Room y Default fuera del reloj de Compose: drenar
            // también el looper hasta que lleguen, para que no aterricen a mitad
            // del arrastre y se cuenten como recomposición del gesto.
            rule.waitUntil(10_000) {
                rule.waitForIdle()
                vm.notes.window.value.start != null
            }
            rule.waitForIdle()
            val recomposer = Recomposer.runningRecomposers.value.single()
            val panel = rule.onNodeWithTag("day_panel")
            fun height() = panel.fetchSemanticsNode().boundsInRoot.height
            val start = height()
            val before = recomposer.changeCount
            panel.performTouchInput { down(Offset(centerX, 30f)) }
            repeat(40) { panel.performTouchInput { moveBy(Offset(0f, -4f), 16) }; rule.waitForIdle() }
            val raised = height()
            repeat(40) { panel.performTouchInput { moveBy(Offset(0f, 4f), 16) }; rule.waitForIdle() }
            val lowered = height()
            assertTrue("El panel debe crecer al subir el dedo", raised > start + 100f)
            assertTrue("El panel debe encogerse al bajar el dedo", lowered < raised - 100f)
            assertEquals("Ningún cuadro del arrastre debe recomponer", before, recomposer.changeCount)
            panel.performTouchInput { up() }
        } finally {
            vm.viewModelScope.cancel()
            db.close()
        }
    }
}
