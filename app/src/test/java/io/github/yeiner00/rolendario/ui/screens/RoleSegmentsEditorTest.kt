package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** El editor de tramos en el formulario Rol, de punta a punta. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoleSegmentsEditorTest {
    @get:Rule val rule = createComposeRule()
    private val dao = ControlledShiftConfigDao()

    private fun open() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("segments-editor", 0)
        prefs.edit().clear().commit()
        val clock = Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC)
        val vm = MainViewModel(app, ShiftRepository(dao), prefs, { clock }, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        rule.setContent { RolendarioTheme { MainScreen(vm) } }
        rule.onNodeWithTag("more_options_button").performClick()
        rule.onNodeWithTag("settings_button").performClick()
    }

    private fun click(tag: String) = rule.onNodeWithTag(tag).performScrollTo().performClick()

    @Test fun `a shortcut edited row by row is saved with its anchor colors and names`() {
        open()
        rule.onNodeWithTag("shortcut_8x8").assertIsSelected()
        click("shortcut_2D-2N-4L")
        rule.onNodeWithTag("shortcut_2D-2N-4L").assertIsSelected()
        rule.onNodeWithTag("segment_name_1").performScrollTo().assertTextContains("Noche")
        rule.assertSegmentDays(2, 4)
        rule.onNodeWithTag("role_preview_strip").performScrollTo()
            .assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription,
                listOf("Ciclo de 8 días: Día 2, Noche 2, Libre 4")))
        // Libres de 4 a 3 y la noche en coral.
        rule.setSegmentDays(2, 3)
        rule.onNodeWithTag("shortcut_2D-2N-4L").assertIsNotSelected()
        click("segment_color_1")
        rule.onNodeWithTag("segment_color_option_4").performClick()
        // Hoy es la 1.ª noche.
        click("anchor_segment_1")
        rule.onNodeWithTag("anchor_day_value").performScrollTo().assertTextContains("de 2", substring = true)
        repeat(2) { click("anchor_day_previous") }
        rule.onNodeWithTag("role_preview_month").performScrollTo().assertExists()
        rule.onNodeWithTag("save_pattern_button").performClick()
        rule.waitUntil(5_000) { dao.writes == 1 }
        val saved = dao.row.value!!
        assertEquals(listOf(
            ShiftSegment(2, true, "Día", hours = "07:00–19:00"),
            ShiftSegment(2, true, "Noche", color = 4, hours = "19:00–07:00"),
            ShiftSegment(3, false)
        ), saved.base.segments)
        assertEquals("2026-12-07" to 1, saved.base.referenceDate to saved.base.anchorSegment)
        assertEquals("Noche", saved.nameOf(ShiftCalculator.stateAt(java.time.LocalDate.parse("2026-12-08"), saved).segment))
    }

    @Test fun `add delete and kind controls show problems inline without disabling anything`() {
        open()
        click("add_segment_button")
        rule.onNodeWithTag("segment_name_1").performScrollTo().assertTextContains("Turno 2")
        rule.onNodeWithTag("segment_row_2").assertExists()
        rule.onNodeWithTag("cycle_error").assertDoesNotExist()
        // El libre pasa a trabajo: falta un tramo libre.
        click("segment_color_2")
        rule.onNodeWithTag("segment_kind_work").performClick()
        rule.onNodeWithTag("cycle_error").performScrollTo().assertTextEquals("El rol necesita al menos un tramo libre")
        rule.onNodeWithTag("save_pattern_button").assertIsNotEnabled()
        rule.onNodeWithTag("role_preview").assertDoesNotExist()
        click("segment_color_2")
        rule.onNodeWithTag("segment_kind_free").performClick()
        rule.onNodeWithTag("cycle_error").assertDoesNotExist()
        // Borrar hasta un solo tramo avisa; el botón sigue activo.
        click("segment_delete_2")
        click("segment_delete_1")
        rule.onNodeWithTag("cycle_error").performScrollTo().assertTextEquals("El rol necesita al menos 2 tramos")
        rule.onNodeWithTag("segment_delete_0").assertIsEnabled()
        rule.onNodeWithTag("segment_days_minus_0").assertIsEnabled()
        rule.waitForIdle()
        assertEquals(0, dao.writes)
    }
}
