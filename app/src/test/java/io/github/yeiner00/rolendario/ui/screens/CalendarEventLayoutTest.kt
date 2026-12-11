package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.DayMark
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CalendarEventLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `guard chip takes its own row above the dots and falls back to a dot when space is short`() {
        val height = mutableStateOf(56)
        rule.setContent { RolendarioTheme {
            CalendarDayEvents("15", false, Color.Black, Color.Green, Color.Magenta,
                true, false, DayNoteCounts(1, 0, listOf(DayMark(GuardShift.NIGHT.name))), { false }, markerStyle = GuardMarkerStyle.CHIP,
                modifier = Modifier.layout { measurable, _ ->
                    val child = measurable.measure(Constraints.fixed(48, height.value))
                    layout(48, height.value) { child.place(0, 0) }
                })
        } }
        val number = rule.onNodeWithTag("day_number").fetchSemanticsNode().boundsInRoot
        val chip = rule.onNodeWithTag("guard_marker").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val pay = rule.onNodeWithTag("pay_marker").fetchSemanticsNode().boundsInRoot
        val note = rule.onNodeWithTag("note_marker").fetchSemanticsNode().boundsInRoot
        assertEquals(48f, chip.width, 0.1f)
        assertTrue(chip.top > number.bottom)
        assertTrue("Los puntos van debajo del chip", pay.top >= chip.bottom && note.top >= chip.bottom)
        rule.onNodeWithText("Guardia").assertExists()

        rule.runOnIdle { height.value = 36 }
        rule.waitForIdle()
        val dot = rule.onNodeWithTag("guard_marker").fetchSemanticsNode().boundsInRoot
        assertEquals(6f, dot.width, 0.1f)
    }

    @Test fun `markers sit below number then stack as labels during downward drag without recomposing`() {
        val drag = AnchoredDraggableState(DayPanelAnchor.Normal).apply {
            updateAnchors(DraggableAnchors {
                DayPanelAnchor.Hidden at 0f
                DayPanelAnchor.Normal at 160f
            })
        }
        rule.setContent { RolendarioTheme {
            CalendarDayEvents("15", false, Color.Black, Color.Green, Color.Magenta,
                true, true, DayNoteCounts(1, 1), { drag.offset < 160f }, markerStyle = GuardMarkerStyle.TRIANGLE,
                modifier = Modifier.layout { measurable, _ ->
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
        tags.forEach { tag ->
            val marker = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            val text = rule.onNode(hasTestTag("event_label") and hasAnyAncestor(hasTestTag(tag)))
                .fetchSemanticsNode().boundsInRoot
            assertEquals(marker.center.x, text.center.x, 0.5f)
        }
        assertEquals(compositions, recomposer.changeCount)
        rule.runOnIdle { drag.dispatchRawDelta(160f) }
        rule.waitForIdle()
        rule.onNodeWithText("Recordar").assertIsNotDisplayed()
        assertEquals(compositions, recomposer.changeCount)
        tags.forEach { rule.onNodeWithTag(it).assertHeightIsEqualTo(6.dp) }
    }

    @Test fun `expanded calendar centers marker text and shows the complete reminder word at phone width`() {
        val date = LocalDate.of(2026, 11, 14)
        rule.setContent { RolendarioTheme {
            CalendarDaysGrid(YearMonth.of(2026, 11), date, ShiftConfig.DEFAULT,
                true, {}, Modifier.fillMaxSize(), noteCounts = mapOf(date to DayNoteCounts(1, 1)))
        } }
        // Con insignias solo pago lleva etiqueta; el apunte con recordar es una campana.
        rule.onAllNodesWithTag("reminder_marker", useUnmergedTree = true).onFirst().assertIsDisplayed()
        rule.onAllNodesWithTag("note_marker", useUnmergedTree = true).assertCountEquals(0)
        for (tag in listOf("pay_marker")) {
            val marker = rule.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst()
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val label = rule.onAllNodes(hasTestTag("event_label") and hasAnyAncestor(hasTestTag(tag)),
                useUnmergedTree = true).onFirst()
            val bounds = label.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertEquals(marker.center.x, bounds.center.x, 0.5f)
            val results = mutableListOf<TextLayoutResult>()
            label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            val result = results.single()
            val glyphCenter = bounds.left + (result.getLineLeft(0) + result.getLineRight(0)) / 2f
            assertEquals("Los glifos de $tag deben quedar centrados", marker.center.x, glyphCenter, 0.5f)
            assertFalse("La palabra de $tag debe caber completa", result.isLineEllipsized(0))
            assertEquals(result.layoutInput.text.length, result.getLineEnd(0, visibleEnd = true))
            assertTrue("Los glifos de $tag deben caber en la etiqueta",
                result.multiParagraph.maxIntrinsicWidth <= bounds.width + 1f)
            assertFalse("La etiqueta de $tag debe caber en altura", result.didOverflowHeight)
        }
        rule.onAllNodesWithText("Pago", useUnmergedTree = true).onFirst().assertIsDisplayed()
        rule.onNodeWithText("Recordar", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun `badges sit in the bottom corner and pay moves beside the number`() {
        val height = mutableStateOf(44)
        val width = mutableStateOf(50)
        rule.setContent { RolendarioTheme {
            CalendarDayEvents("15", true, Color.Black, Color.Green, Color.Magenta,
                true, true, DayNoteCounts(2, 1, listOf(DayMark(GuardShift.DAY.name))), { false },
                modifier = Modifier.layout { measurable, _ ->
                    val child = measurable.measure(Constraints.fixed(width.value, height.value))
                    layout(width.value, height.value) { child.place(0, 0) }
                }, markerStyle = GuardMarkerStyle.ICONS)
        } }
        fun bounds(tag: String) = rule.onNodeWithTag(tag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val number = rule.onNodeWithTag("day_number").fetchSemanticsNode().boundsInRoot
        val guard = bounds("mark_marker_DAY")
        // Guardia y apunte: esquina inferior izquierda, dentro de la línea del bloque.
        assertEquals(4f, guard.left, 0.5f)
        assertEquals(42f, guard.bottom, 0.5f)
        assertTrue(guard.top > number.bottom)
        // Con recordar, la insignia del apunte es la campana; una sola por día.
        val apunte = bounds("reminder_marker")
        rule.onNodeWithTag("note_marker").assertDoesNotExist()
        assertEquals(guard.top, apunte.top, 0.1f)
        assertEquals(guard.right + 2f, apunte.left, 0.5f)
        // Pago y feriado: esquina superior derecha a 4dp de los bordes, como las insignias
        // abajo a la izquierda; el segundo punto va debajo del primero.
        val pay = bounds("pay_marker")
        val holiday = bounds("holiday_marker")
        assertEquals(46f, pay.right, 0.5f)
        assertEquals(4f, pay.top, 0.5f)
        assertEquals(pay.left, holiday.left, 0.1f)
        assertEquals(pay.bottom + 2f, holiday.top, 0.5f)
        assertTrue("Fuera del círculo de hoy (radio 13): $pay", pay.left >= 25f + 13f)
        rule.onAllNodesWithTag("event_overflow").fetchSemanticsNodes()
            .forEach { assertFalse(it.layoutInfo.isPlaced) }

        rule.runOnIdle { height.value = 80 }
        rule.waitForIdle()
        assertEquals(78f, bounds("mark_marker_DAY").bottom, 0.5f)
        assertEquals(pay.top, bounds("pay_marker").top, 0.1f)

        // Celda angosta: los puntos vuelven bajo el número sin tapar las insignias.
        rule.runOnIdle { width.value = 40 }
        rule.waitForIdle()
        val narrowGuard = bounds("mark_marker_DAY")
        val narrowBell = bounds("reminder_marker")
        val narrowPay = bounds("pay_marker")
        assertTrue(narrowPay.top > number.bottom)
        assertFalse(narrowPay.overlaps(narrowGuard) || narrowPay.overlaps(narrowBell))
    }

    @Test fun `dots clear the today and selection circle when the cell has room`() {
        rule.setContent { RolendarioTheme {
            CalendarDayEvents("15", true, Color.Black, Color.Green, Color.Magenta,
                true, false, DayNoteCounts(1, 0), { false }, markerStyle = GuardMarkerStyle.TRIANGLE,
                modifier = Modifier.layout { measurable, _ ->
                    val child = measurable.measure(Constraints.fixed(50, 50))
                    layout(50, 50) { child.place(0, 0) }
                })
        } }
        val number = rule.onNodeWithTag("day_number").fetchSemanticsNode().boundsInRoot
        val dot = rule.onNodeWithTag("pay_marker", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        // El círculo sobresale 3dp bajo la línea del número (20sp); los puntos
        // empiezan 4dp más abajo, sin tocarlo.
        val line = with(rule.density) { 20.sp.toPx() }
        assertEquals(number.top + line + 7f, dot.top, 0.5f)
    }

    @Test fun `labels of the enlarged month clear the today and selection circle`() {
        rule.setContent { RolendarioTheme {
            CalendarDayEvents("15", true, Color.Black, Color.Green, Color.Magenta,
                true, false, DayNoteCounts(1, 0), { true }, markerStyle = GuardMarkerStyle.TRIANGLE,
                modifier = Modifier.layout { measurable, _ ->
                    val child = measurable.measure(Constraints.fixed(48, 108))
                    layout(48, 108) { child.place(0, 0) }
                })
        } }
        val number = rule.onNodeWithTag("day_number").fetchSemanticsNode().boundsInRoot
        val label = rule.onNodeWithTag("pay_marker", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val line = with(rule.density) { 20.sp.toPx() }
        assertEquals(number.top + line + 7f, label.top, 0.5f)
    }

    @Test fun `crowded dates reserve a counter and never draw labels beyond the cell`() {
        rule.setContent { RolendarioTheme {
            CalendarDayEvents("15", false, Color.Black, Color.Green, Color.Magenta,
                true, true, DayNoteCounts(100, 2), { true }, markerStyle = GuardMarkerStyle.TRIANGLE,
                modifier = Modifier.layout { measurable, _ ->
                    val child = measurable.measure(Constraints.fixed(48, 108))
                    layout(48, 108) { child.place(0, 0) }
                }.testTag("cell"))
        } }
        // Cuatro filas bajo el círculo del número: tres etiquetas y los 101 eventos restantes.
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
        rule.setContent { RolendarioTheme {
            DayDetailPanel(date.value, ShiftConfig.DEFAULT, Modifier.height(320.dp),
                notes = notes.value, notesLoading = loading.value, notesError = error.value)
        } }
        rule.onNodeWithText("Nada para este día").assertIsDisplayed()
        rule.runOnIdle { loading.value = true }
        rule.onNodeWithTag("day_empty_message").assertDoesNotExist()
        rule.onNodeWithText("Cargando detalles…").assertDoesNotExist()
        rule.runOnIdle { loading.value = false; error.value = true }
        rule.onNodeWithTag("day_empty_message").assertDoesNotExist()
        rule.onNodeWithText("No se pudieron cargar los apuntes.").assertIsDisplayed()
        rule.onNodeWithText("Reintentar").assertIsDisplayed().assertHasClickAction()
        rule.runOnIdle { error.value = false; notes.value = listOf(DayNote("1", date.value.toString(), "Revisión")) }
        rule.onNodeWithTag("day_empty_message").assertDoesNotExist()
        rule.runOnIdle { notes.value = emptyList(); date.value = LocalDate.of(2026, 9, 15) }
        rule.onNodeWithTag("day_empty_message").assertDoesNotExist()
        rule.runOnIdle { date.value = LocalDate.of(2026, 9, 14) }
        rule.onNodeWithTag("day_empty_message").assertDoesNotExist()
    }
}
