package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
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
            DayNote("g", today.toString(), "", guard = GuardShift.NIGHT.name)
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
    }

    @Test fun `the menu says Guardia even when the day already has one`() {
        val past = today.minusDays(3)
        show(past, listOf(DayNote("g", past.toString(), "", guard = GuardShift.DAY.name)))
        rule.onNodeWithTag("add_day_note").performClick()
        rule.onNodeWithTag("add_entry_note").assertIsDisplayed()
        rule.onNodeWithTag("add_entry_guard").assert(hasText("Guardia"))
        rule.onNodeWithText("Cambiar guardia").assertDoesNotExist()
    }
}
