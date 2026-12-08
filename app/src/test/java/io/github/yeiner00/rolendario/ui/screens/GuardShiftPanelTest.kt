package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w393dp-h851dp-mdpi")
class GuardShiftPanelTest {
    @get:Rule val rule = createComposeRule()
    private val today = LocalDate.of(2026, 12, 5)

    private fun show(date: LocalDate, notes: List<DayNote>, onAdd: (DayEntryKind) -> Unit = {}) {
        rule.setContent {
            RolendarioTheme {
                DayDetailPanel(date, ShiftConfig.DEFAULT, Modifier.height(420.dp), notes = notes,
                    onAddNote = onAdd, today = today)
            }
        }
    }

    @Test fun `guard card comes first with its shift and hours`() {
        val notes = listOf(
            DayNote("n", today.toString(), "Relevo a las 18:00"),
            DayNote("g", today.toString(), "", markId = GuardShift.NIGHT.name)
        )
        show(today, notes)
        rule.onNodeWithText("Guardia de noche").assertIsDisplayed()
        rule.onNodeWithText("00:00–11:00").assertIsDisplayed()
        val guardTop = rule.onNodeWithTag("note_g").fetchSemanticsNode().boundsInRoot.top
        val noteTop = rule.onNodeWithTag("note_n").fetchSemanticsNode().boundsInRoot.top
        assert(guardTop < noteTop) { "La guardia debe ir antes que las notas" }
    }

    @Test fun `add menu offers apunte and guard and reports the choice`() {
        var picked: DayEntryKind? = null
        show(today, emptyList()) { picked = it }
        rule.onNodeWithTag("add_day_note").performClick()
        rule.onNodeWithText("Apunte").assertIsDisplayed()
        rule.onNodeWithText("Guardia").assertIsDisplayed()
        rule.onNodeWithTag("add_entry_guard").performClick()
        rule.runOnIdle { assertEquals(DayEntryKind.GUARD, picked) }
    }

    @Test fun `add menu opens above the button aligned to its right edge`() {
        val provider = AboveAnchorPositionProvider()
        val window = IntSize(400, 800)
        val menu = IntSize(160, 112)
        // Con espacio abajo igual va arriba.
        assertEquals(IntOffset(373 - 160, 500 - 112),
            provider.calculatePosition(IntRect(325, 500, 373, 530), window, LayoutDirection.Ltr, menu))
        // Sin espacio arriba, abajo; nunca fuera de la ventana.
        assertEquals(IntOffset(0, 70),
            provider.calculatePosition(IntRect(40, 40, 100, 70), window, LayoutDirection.Ltr, menu))
        // En horizontal el ancho de ventana descuenta el recorte de la cámara (2340 - 127)
        // pero el botón no: el menú sigue alineado al botón, no al ancho recortado.
        assertEquals(IntOffset(2283 - 315, 499 - 315),
            provider.calculatePosition(IntRect(2148, 499, 2283, 634), IntSize(2213, 1080),
                LayoutDirection.Ltr, IntSize(315, 315)))
    }

    @Test fun `the menu says Guardia even when the day already has one`() {
        val past = today.minusDays(3)
        show(past, listOf(DayNote("g", past.toString(), "", markId = GuardShift.DAY.name)))
        rule.onNodeWithTag("add_day_note").performClick()
        rule.onNodeWithTag("add_entry_note").assertIsDisplayed()
        rule.onNodeWithTag("add_entry_guard").assert(hasText("Guardia"))
        rule.onNodeWithText("Cambiar guardia").assertDoesNotExist()
    }

    @Test fun `the menu shows the current guard next to Guardia`() {
        show(today, listOf(DayNote("g", today.toString(), "", markId = GuardShift.NIGHT.name)))
        rule.onNodeWithTag("add_day_note").performClick()
        rule.onNodeWithTag("add_entry_current_guard", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("add_entry_guard")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Ya tiene guardia de noche"))
        rule.onNodeWithTag("add_entry_menu")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Agregar al día"))
    }

    @Test fun `a day without guard shows no indicator in the menu`() {
        show(today, listOf(DayNote("n", today.toString(), "Relevo")))
        rule.onNodeWithTag("add_day_note").performClick()
        rule.onNodeWithTag("add_entry_current_guard", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun `TalkBack reads each card once and names what the tap does`() {
        val notes = listOf(
            DayNote("g", today.toString(), "", markId = GuardShift.NIGHT.name),
            DayNote("n", today.toString(), "Relevo a las 18:00")
        )
        show(today, notes)
        val guard = rule.onNodeWithTag("note_g").fetchSemanticsNode().config
        // Solo el texto: ni el escudo ni la luna repiten "Guardia de noche".
        assertEquals(listOf("Guardia de noche", "00:00–11:00"),
            guard.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text })
        assertEquals(emptyList<String>(),
            guard.getOrNull(SemanticsProperties.ContentDescription).orEmpty())
        assertEquals("Cambiar guardia",
            guard[SemanticsActions.OnClick].label)
        assertEquals("Editar apunte", rule.onNodeWithTag("note_n").fetchSemanticsNode()
            .config[SemanticsActions.OnClick].label)
    }

    @Test fun `the holiday notice is a single TalkBack stop`() {
        // 25 dic: Navidad. Un solo nodo con el ícono y el nombre fusionados.
        show(LocalDate.of(2026, 12, 25), emptyList())
        rule.onNodeWithTag("holiday_card")
            .assert(hasContentDescription("Feriado"))
            .assert(hasText("Navidad", substring = true))
        rule.onAllNodesWithContentDescription("Feriado").assertCountEquals(1)
    }

    @Test fun `the header says which shift the day belongs to`() {
        show(today, emptyList())
        val config = ShiftConfig.DEFAULT
        val expected = if (io.github.yeiner00.rolendario.utils.ShiftCalculator.isWorkDay(today, config))
            config.workLabel else config.freeLabel
        rule.onNodeWithTag("day_detail_date", useUnmergedTree = true)
            .assertTextEquals("Sábado 5 dic  ·  Hoy  ·  $expected")
    }
}
