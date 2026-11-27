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
import io.github.yeiner00.rolendario.RolendarioApp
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
@Config(sdk = [36], qualifiers = "w411dp-h891dp-port")
class FullScreenPanelRecompositionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun `dragging the day panel up and down on the full screen never recomposes`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("full-screen-panel", 0)
        prefs.edit().clear().commit()
        val vm = MainViewModel(app, ShiftRepository(ControlledShiftConfigDao()), prefs,
            savedStateHandle = androidx.lifecycle.SavedStateHandle())
        try {
            rule.setContent { RolendarioTheme { RolendarioApp(vm) } }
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
        }
    }
}
