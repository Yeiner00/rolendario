package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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

    @Test fun `the hours of a shift are changed with two clocks and reach the saved role`() {
        open()
        click("shortcut_2D-2N-4L")
        rule.onNodeWithTag("segment_hours_0").performScrollTo().assertTextEquals("07:00 – 19:00")
        rule.onNodeWithTag("segment_hours_1").performScrollTo()
            .assertTextEquals("19:00 – 07:00", "Termina al día siguiente.")
            .assertContentDescriptionEquals("Horario de Noche: 19:00 – 07:00, Termina al día siguiente.")
        // Los libres no llevan horario.
        rule.onNodeWithTag("segment_hours_2").assertDoesNotExist()
        click("segment_hours_0")
        rule.onNodeWithText("Hora de inicio").assertExists()
        rule.onNodeWithTag("time_picker_confirm").performClick()
        rule.onNodeWithText("Hora de finalización").assertExists()
        rule.onNodeWithTag("time_picker_confirm").performClick()
        rule.onNodeWithTag("segment_hours_0").assertTextEquals("07:00 – 19:00")
        click("segment_hours_remove_1")
        rule.onNodeWithTag("segment_hours_1").performScrollTo().assertTextEquals("Agregar horario")
        rule.onNodeWithTag("segment_hours_remove_1").assertDoesNotExist()
        rule.onNodeWithTag("save_pattern_button").performClick()
        rule.waitUntil(5_000) { dao.writes == 1 }
        assertEquals(listOf("07:00–19:00", null, null), dao.row.value!!.base.segments.map { it.hours })
    }

    /** Solo el editor, con los relojes respondidos por [picks] (null = cancelar). */
    private fun editor(picks: MutableList<java.time.LocalTime?>, proposed: MutableList<java.time.LocalTime>): () -> SettingsDraft {
        val config = io.github.yeiner00.rolendario.data.entity.ShiftConfig.DEFAULT
        val shortcut = roleShortcuts(testResources).first { it.key == "2D-2N-4L" }
        var draft by androidx.compose.runtime.mutableStateOf(
            SettingsDraft.from(config, java.time.LocalDate.parse("2026-12-07")).withShortcut(shortcut))
        rule.setContent { RolendarioTheme {
            RoleSegmentsEditor(draft, { draft = it }, enabled = true, pickTime = { current, onPicked ->
                proposed += current
                picks.removeAt(0)?.let(onPicked)
            })
        } }
        return { draft }
    }

    @Test fun `moving the start proposes the end that keeps the length`() {
        val proposed = mutableListOf<java.time.LocalTime>()
        fun at(hour: Int) = java.time.LocalTime.of(hour, 0)
        val draft = editor(mutableListOf(at(6), at(18), at(18), at(6)), proposed)
        rule.onNodeWithTag("segment_hours_0").performClick()
        rule.onNodeWithTag("segment_hours_1").performClick()
        assertEquals(listOf(at(7), at(18), at(19), at(6)), proposed)
        assertEquals(listOf("06:00–18:00", "18:00–06:00", null), draft().segments.map { it.hours })
    }

    @Test fun `cancelling either clock keeps the hours and equal times are a full day`() {
        fun at(hour: Int) = java.time.LocalTime.of(hour, 0)
        val draft = editor(mutableListOf(null, at(5), null, at(6), at(6)), mutableListOf())
        repeat(2) {
            rule.onNodeWithTag("segment_hours_0").performClick()
            assertEquals("07:00–19:00", draft().segments[0].hours)
        }
        rule.onNodeWithTag("segment_hours_0").performClick()
        rule.onNodeWithTag("segment_hours_0").assertTextEquals("06:00 – 06:00", "24 horas: termina al día siguiente.")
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
