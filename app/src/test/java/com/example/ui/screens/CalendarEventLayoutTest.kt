package com.example.ui.screens

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.data.entity.DayNote
import com.example.data.entity.DayNoteCounts
import com.example.data.entity.ShiftConfig
import com.example.ui.calendar.DayPanelAnchor
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-mdpi")
class CalendarEventLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `markers sit below number then stack as labels during downward drag without recomposing`() {
        val drag = AnchoredDraggableState(DayPanelAnchor.Normal).apply {
            updateAnchors(DraggableAnchors {
                DayPanelAnchor.Hidden at 0f
                DayPanelAnchor.Normal at 160f
            })
        }
        rule.setContent { MyApplicationTheme {
            CalendarDayEvents("15", false, Color.Black, Color.Green, Color.Magenta,
                true, true, DayNoteCounts(1, 1), { drag.offset < 160f },
                Modifier.layout { measurable, _ ->
                    val height = (50 + (160 - drag.offset) * 0.4f).roundToInt()
                    val child = measurable.measure(Constraints.fixed(48, height))
                    layout(48, height) { child.place(0, 0) }
                })
        } }
        val tags = listOf("pay_marker", "holiday_marker", "note_marker", "reminder_marker")
        val initial = tags.map { rule.onNodeWithTag(it).assertIsDisplayed().fetchSemanticsNode() }
        val number = rule.onNodeWithTag("day_number").fetchSemanticsNode().boundsInRoot
        initial.forEach { assertTrue(it.boundsInRoot.top > number.bottom) }
        initial.zipWithNext().forEach { (left, right) ->
            assertEquals(left.boundsInRoot.top, right.boundsInRoot.top, 0.1f)
            assertTrue(left.boundsInRoot.right < right.boundsInRoot.left)
        }
        val recomposer = Recomposer.runningRecomposers.value.single()
        val compositions = recomposer.changeCount
        rule.runOnIdle { drag.dispatchRawDelta(-160f) }
        rule.waitForIdle()
        listOf("Pago", "Feriado", "Nota", "Recordar").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        val labels = tags.map { rule.onNodeWithTag(it).assertIsDisplayed().fetchSemanticsNode() }
        assertEquals(initial.map { it.id }, labels.map { it.id })
        labels.zipWithNext().forEach { (above, below) ->
            assertEquals(above.boundsInRoot.left, below.boundsInRoot.left, 0.1f)
            assertTrue(above.boundsInRoot.bottom < below.boundsInRoot.top)
        }
        assertEquals(compositions, recomposer.changeCount)
        rule.runOnIdle { drag.dispatchRawDelta(160f) }
        rule.waitForIdle()
        rule.onNodeWithText("Recordar").assertIsNotDisplayed()
        assertEquals(compositions, recomposer.changeCount)
        tags.forEach { rule.onNodeWithTag(it).assertHeightIsEqualTo(6.dp) }
    }

    @Test fun `crowded dates reserve a counter and never draw labels beyond the cell`() {
        rule.setContent { MyApplicationTheme {
            CalendarDayEvents("15", false, Color.Black, Color.Green, Color.Magenta,
                true, true, DayNoteCounts(100, 2), { true },
                Modifier.layout { measurable, _ ->
                    val child = measurable.measure(Constraints.fixed(48, 100))
                    layout(48, 100) { child.place(0, 0) }
                }.testTag("cell"))
        } }
        // Cuatro filas disponibles: tres etiquetas y los 101 eventos restantes.
        rule.onNodeWithText("+101").assertIsDisplayed()
        val cell = rule.onNodeWithTag("cell").fetchSemanticsNode().boundsInRoot
        rule.onAllNodesWithTag("event_label").fetchSemanticsNodes().forEach {
            assertTrue(it.boundsInRoot.bottom <= cell.bottom)
            assertTrue(it.boundsInRoot.right <= cell.right)
        }
        rule.onNodeWithText("+101").assertIsDisplayed()
    }

    @Test fun `empty message appears only after loading with no events or errors`() {
        val notes = mutableStateOf(emptyList<DayNote>())
        val loading = mutableStateOf(false)
        val error = mutableStateOf(false)
        val date = mutableStateOf(LocalDate.of(2026, 9, 16))
        rule.setContent { MyApplicationTheme {
            DayDetailPanel(date.value, ShiftConfig.DEFAULT, Modifier.height(320.dp),
                notes = notes.value, notesLoading = loading.value, notesError = error.value)
        } }
        rule.onNodeWithText("No hay nada para hoy").assertIsDisplayed()
        rule.runOnIdle { loading.value = true }
        rule.onNodeWithTag("day_empty_message").assertDoesNotExist()
        rule.runOnIdle { loading.value = false; error.value = true }
        rule.onNodeWithTag("day_empty_message").assertDoesNotExist()
        rule.runOnIdle { error.value = false; notes.value = listOf(DayNote("1", date.value.toString(), "Revisión")) }
        rule.onNodeWithTag("day_empty_message").assertDoesNotExist()
        rule.runOnIdle { notes.value = emptyList(); date.value = LocalDate.of(2026, 9, 15) }
        rule.onNodeWithTag("day_empty_message").assertDoesNotExist()
        rule.runOnIdle { date.value = LocalDate.of(2026, 9, 14) }
        rule.onNodeWithTag("day_empty_message").assertDoesNotExist()
    }
}
