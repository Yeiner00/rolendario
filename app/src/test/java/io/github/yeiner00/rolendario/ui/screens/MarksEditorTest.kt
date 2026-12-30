package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.data.entity.MarkDraft
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Más opciones → Marcas: sugerencias, crear, editar, ordenar y eliminar con aviso. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w393dp-h851dp-mdpi")
class MarksEditorTest {
    @get:Rule val rule = createComposeRule()
    // Catálogo de prueba que se comporta como el repositorio: agrega al final y mueve en orden.
    private val marks = mutableStateListOf<Mark>()
    private val moves = mutableListOf<Pair<String, Int>>()
    private val deleted = mutableListOf<String>()
    private var dismissed = false
    private val picks = mutableListOf<LocalTime?>()

    private fun show(vararg initial: Mark, uses: Map<String, Int> = emptyMap()) {
        marks += initial
        rule.setContent { RolendarioTheme {
            MarksDialog(
                marks = marks, uses = uses,
                onCreate = { draft, id -> marks += draft.toMark(id?.takeIf { wanted -> marks.none { it.id == wanted } } ?: "m${marks.size}", marks.size) },
                onUpdate = { id, draft -> marks.replaceAll { if (it.id == id) draft.toMark(id, it.position) else it } },
                onMove = { id, index -> moves += id to index },
                onDelete = { id -> deleted += id; marks.removeAll { it.id == id } },
                onDismiss = { dismissed = true },
                pickTime = { _, onPicked -> picks.removeAt(0)?.let(onPicked) }
            )
        } }
    }

    @Test fun `an empty catalog explains marks and adds a suggestion with one tap`() {
        show()
        rule.onNodeWithText("Lo que anotas en un día", substring = true).assertIsDisplayed()
        rule.onNodeWithTag("mark_suggestion_Guardia de noche").performScrollTo().performClick()
        assertEquals(listOf(Mark.guard(GuardShift.NIGHT).copy(position = 0, defaultAlerts = "1@22:00")), marks.toList())
        // La sugerencia ya agregada desaparece; la marca aparece en la lista.
        rule.onNodeWithTag("mark_suggestion_Guardia de noche").assertDoesNotExist()
        rule.onNodeWithTag("mark_row_NIGHT").assertIsDisplayed()
        rule.onNodeWithTag("marks_done").performClick()
        assertTrue(dismissed)
    }

    private fun assertAlignedChoices() {
        fun bounds(tag: String) = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        val field = bounds("mark_form_name")
        val icons = MarkIcons.common.map { bounds("mark_icon_${it.key}") }
        val colors = MarkPalette.pickerColors.map { bounds("mark_color_${it.key}") }
        assertEquals(MarkPalette.colors.toSet(), MarkPalette.pickerColors.toSet())
        assertEquals(15, icons.size)
        assertEquals(10, colors.size)
        for (row in (icons + colors).chunked(5)) {
            assertEquals(1, row.map { it.top }.distinct().size)
            assertEquals((row.first().left - field.left).value, (field.right - row.last().right).value, 1f)
            row.forEachIndexed { i, box ->
                assertEquals(icons[i].left.value, box.left.value, 1f)
                assertEquals(48f, (box.right - box.left).value, 1f)
            }
        }
    }

    @Test fun iconsAndColorsShareColumnsAndNewColorsCanBeSaved() {
        show()
        rule.onNodeWithTag("mark_new").performScrollTo().performClick()
        assertAlignedChoices()
        rule.onNodeWithTag("mark_form_name").performTextInput("Fiesta")
        rule.onNodeWithTag("mark_color_gold").performScrollTo().performClick()
        rule.onNodeWithTag("mark_form_save").performClick()
        assertEquals("gold", marks.single().color)
        rule.onNodeWithTag("mark_row_m0").performClick()
        rule.onNodeWithTag("mark_color_gold").assertIsSelected()
        rule.onNodeWithTag("mark_color_sky").performScrollTo().performClick()
        rule.onNodeWithTag("mark_form_save").performClick()
        assertEquals("sky", marks.single().color)
    }

    @Test fun birthdayIsAvailableWithoutExpandingAndHasNoDefaultAlarm() {
        show()
        rule.onNodeWithTag("mark_suggestion_Cumpleaños").performScrollTo().performClick()
        assertEquals(MarkDraft("Cumpleaños", "cake", color = "pink"), marks.single().draft)
        rule.onNodeWithTag("mark_suggestion_Cumpleaños").assertDoesNotExist()
        rule.onNodeWithTag("mark_row_m0").performClick()
        rule.onNodeWithTag("mark_icon_cake").assertContentDescriptionEquals("Cumpleaños").assertIsSelected()
        rule.onNodeWithTag("mark_icon_pets").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "+w320dp-h568dp-mdpi")
    fun extraIconStaysVisibleWhenCollapsedAndWhenReopeningOnSmallScreens() {
        show()
        rule.onNodeWithTag("mark_new").performScrollTo().performClick()
        assertAlignedChoices()
        rule.onNodeWithTag("mark_form_name").performTextInput("Viaje")
        rule.onNodeWithText("Ver más íconos").performScrollTo().performClick()
        rule.onNodeWithTag("mark_icon_flight").performScrollTo().performClick()
        rule.onNodeWithText("Ver menos íconos").performScrollTo().performClick()
        rule.onNodeWithTag("mark_icon_flight").performScrollTo().assertIsSelected()
        rule.onNodeWithTag("mark_icon_beach").assertDoesNotExist()
        rule.onNodeWithTag("mark_form_save").performClick()
        assertEquals("flight", marks.single().icon)
        rule.onNodeWithTag("mark_row_m0").performScrollTo().performClick()
        rule.onNodeWithTag("mark_icon_flight").performScrollTo().assertIsSelected()
        rule.onNodeWithTag("mark_form_mode_letters").performScrollTo().performClick()
        rule.onNodeWithTag("mark_icons_toggle").assertDoesNotExist()
        rule.onNodeWithTag("mark_form_mode_icon").performScrollTo().performClick()
        rule.onNodeWithTag("mark_icon_flight").assertIsSelected()
        rule.onNodeWithTag("mark_icon_star").performScrollTo().performClick()
        rule.onNodeWithTag("mark_icon_flight").assertDoesNotExist()
    }

    @Test fun `a new mark with letters, color and hours`() {
        show(Mark.guard(GuardShift.DAY))
        rule.onNodeWithTag("mark_new").performScrollTo().performClick()
        rule.onNodeWithText("Nueva marca").assertIsDisplayed()
        rule.onNodeWithTag("mark_form_save").assertIsNotEnabled()
        rule.onNodeWithTag("mark_form_name").performTextInput("Retén")
        rule.onNodeWithTag("mark_form_mode_letters").performClick()
        rule.onNodeWithTag("mark_form_letters").performTextInput("RTX")
        rule.onNodeWithTag("mark_color_red").performScrollTo().performClick()
        rule.onNodeWithTag("mark_form_hours_switch").assertDoesNotExist()
        picks.addAll(listOf(LocalTime.of(22, 0), LocalTime.of(6, 0)))
        rule.onNodeWithTag("add_hours").performScrollTo().performClick()
        rule.onNodeWithText("22:00 – 06:00").assertExists()
        rule.onNodeWithText("Termina al día siguiente.").assertExists()
        rule.onNodeWithTag("mark_form_save").assertIsEnabled().performClick()
        // Las letras se recortan a dos al escribir.
        assertEquals(MarkDraft("Retén", "star", "RT", "red", "22:00–06:00").toMark("m1", 1), marks.last())
        rule.onNodeWithTag("mark_row_m1").assertIsDisplayed()
    }

    @Test fun cancelledEditAndRemovalKeepDefaultReminders() {
        val night = Mark.guard(GuardShift.NIGHT).copy(defaultAlerts = "1@22:00")
        show(night)
        rule.onNodeWithTag("mark_row_NIGHT").performClick()
        picks.addAll(listOf(LocalTime.of(21, 0), null))
        rule.onNodeWithTag("edit_hours").performScrollTo().performClick()
        rule.onNodeWithText("00:00 – 11:00").assertExists()
        rule.onNodeWithTag("mark_form_save").assertIsNotEnabled()
        rule.onNodeWithTag("remove_hours").performScrollTo().performClick()
        rule.onNodeWithTag("add_hours").assertExists()
        rule.onNodeWithTag("alert_0").assertExists()
        rule.onNodeWithTag("mark_form_save").performClick()
        assertEquals(night.copy(hours = null), marks.single())
    }

    @Test fun `a repeated name is explained and cannot be saved`() {
        show(Mark.guard(GuardShift.DAY))
        rule.onNodeWithTag("mark_new").performScrollTo().performClick()
        rule.onNodeWithTag("mark_form_name").performTextInput("guardia de DÍA")
        rule.onNodeWithTag("mark_form_problem").performScrollTo().assertTextEquals("Ya hay una marca con ese nombre.")
        rule.onNodeWithTag("mark_form_save").assertIsNotEnabled()
        // Cancelar vuelve a la lista sin cambiar nada.
        rule.onNodeWithText("Cancelar").performClick()
        rule.onNodeWithTag("mark_row_DAY").assertIsDisplayed()
        assertEquals(1, marks.size)
    }

    @Test fun `editing changes the icon and keeps the id`() {
        show(Mark.guard(GuardShift.DAY), Mark.guard(GuardShift.NIGHT))
        rule.onNodeWithTag("mark_row_NIGHT").performClick()
        rule.onNodeWithText("Editar marca").assertIsDisplayed()
        rule.onNodeWithTag("mark_form_save").assertIsNotEnabled()
        rule.onNodeWithTag("mark_icon_star").performScrollTo().performClick()
        rule.onNodeWithTag("mark_icon_star").assertIsSelected()
        rule.onNodeWithTag("mark_form_save").performClick()
        assertEquals(Mark.guard(GuardShift.NIGHT).copy(icon = "star"), marks.single { it.id == "NIGHT" })
    }

    @Test fun `arrows reorder and stop at the ends`() {
        show(Mark.guard(GuardShift.DAY), Mark.guard(GuardShift.NIGHT))
        rule.onNodeWithTag("mark_up_DAY").assertIsNotEnabled()
        rule.onNodeWithTag("mark_down_NIGHT").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Subir Guardia de noche").performClick()
        rule.onNodeWithTag("mark_down_DAY").performClick()
        assertEquals(listOf("NIGHT" to 0, "DAY" to 1), moves)
    }

    @Test fun `deleting warns how many records stay`() {
        show(Mark.guard(GuardShift.DAY), Mark.guard(GuardShift.NIGHT), uses = mapOf("NIGHT" to 12))
        rule.onNodeWithTag("mark_row_NIGHT").assert(hasText("00:00–11:00 · 12 registros", substring = true))
        rule.onNodeWithTag("mark_row_NIGHT").performClick()
        rule.onNodeWithTag("mark_form_delete").performClick()
        rule.onNodeWithText("¿Eliminar «Guardia de noche»?").assertIsDisplayed()
        rule.onNodeWithTag("mark_delete_message").assert(hasText("Tiene 12 registros", substring = true))
        // Cancelar vuelve al formulario; eliminar, a la lista.
        rule.onNodeWithText("Cancelar").performClick()
        rule.onNodeWithText("Editar marca").assertIsDisplayed()
        rule.onNodeWithTag("mark_form_delete").performClick()
        rule.onNodeWithTag("mark_delete_confirm").performClick()
        assertEquals(listOf("NIGHT"), deleted)
        rule.onNodeWithText("Marcas").assertIsDisplayed()
        rule.onNodeWithTag("mark_row_NIGHT").assertDoesNotExist()
        // La guardia de noche vuelve a ofrecerse como sugerencia.
        rule.onNodeWithTag("mark_suggestion_Guardia de noche").assertExists()
    }

    @Test fun `a mark without records says so before deleting`() {
        show(Mark.guard(GuardShift.DAY))
        rule.onNodeWithTag("mark_row_DAY").performClick()
        rule.onNodeWithTag("mark_form_delete").performClick()
        rule.onNodeWithTag("mark_delete_message").assertTextEquals("No tiene registros en el calendario.")
    }
}
