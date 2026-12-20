package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
class CalendarWeekTransitionTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var drag: AnchoredDraggableState<DayPanelAnchor>
    private lateinit var scope: CoroutineScope
    private val selected = mutableStateOf(LocalDate.of(2026, 9, 15))

    private fun show(height: Int = 700, fontScale: Float = 1f, initial: DayPanelAnchor = DayPanelAnchor.Normal,
                     legendFades: Boolean = false) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                RolendarioTheme {
                    drag = remember(initial) { AnchoredDraggableState(initial) }
                    scope = rememberCoroutineScope()
                    CalendarPanelLayout(
                        modifier = Modifier.width(360.dp).height(height.dp), compactWeek = true,
                        // Como en la pantalla principal: la leyenda se apaga en la semana.
                        legendVisibility = if (legendFades) {
                            {
                                val anchors = drag.anchors
                                legendVisibilityFor(drag.offset, anchors.positionOf(DayPanelAnchor.Normal),
                                    anchors.positionOf(DayPanelAnchor.Expanded))
                            }
                        } else {
                            { 1f }
                        },
                        legendHiddenInWeek = legendFades,
                        calendar = {
                            CalendarDaysGrid(YearMonth.of(2026, 9), selected.value, ShiftConfig.DEFAULT,
                                true, { selected.value = it }, Modifier.fillMaxSize(),
                                noteCounts = mapOf(LocalDate.of(2026, 9, 15) to DayNoteCounts(notes = 1)), panelDragState = drag)
                        },
                        legend = { Box(Modifier.fillMaxWidth().height(50.dp).testTag("week_legend")) },
                        panel = {
                            DayPanelSection(height.dp, drag, scope, selected.value, ShiftConfig.DEFAULT,
                                drag.settledValue == DayPanelAnchor.Expanded, compactWeek = true)
                        }
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    private fun day(number: Int, month: String = "septiembre") = rule.onNode(
        SemanticsMatcher("$number $month") {
            it.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
                .any { label -> label.startsWith("Día $number, $month de 2026,") }
        }
    )

    private fun snap(anchor: DayPanelAnchor) {
        rule.runOnIdle { scope.launch { drag.snapTo(anchor) } }
        rule.waitForIdle()
    }

    @Test fun `expanded shows seven readable days around selection and normal restores month`() {
        show()
        day(1).assertIsDisplayed()
        day(30).assertIsDisplayed()
        snap(DayPanelAnchor.Expanded)
        for (date in 13..19) day(date).assertIsDisplayed()
        day(12).assertIsNotDisplayed()
        day(20).assertIsNotDisplayed()
        val week = day(15).fetchSemanticsNode().boundsInRoot
        assertTrue("A week cell must keep a useful height: $week; grid=" +
            rule.onNodeWithTag("calendar_grid").fetchSemanticsNode().boundsInRoot + "; header=" +
            rule.onNodeWithText("Dom").fetchSemanticsNode().boundsInRoot, week.height >= 48f)
        rule.onNodeWithTag("note_marker", useUnmergedTree = true).assertIsDisplayed()
        rule.onNode(hasTestTag("holiday_marker") and hasAnyAncestor(
            hasContentDescription("Día 15, septiembre de 2026", substring = true)),
            useUnmergedTree = true).assertIsDisplayed()
        day(17).performClick().assertIsSelected()
        assertEquals(LocalDate.of(2026, 9, 17), selected.value)
        snap(DayPanelAnchor.Normal)
        day(1).assertIsDisplayed()
        day(30).assertIsDisplayed()
        day(17).assertIsSelected()
        snap(DayPanelAnchor.Hidden)
        day(1).assertIsDisplayed()
        day(30).assertIsDisplayed()
    }

    @Test fun `continuous collapse and reversal move rows without composition or new cells`() {
        show()
        val initialId = day(15).fetchSemanticsNode().id
        val initialCellHeight = day(15).fetchSemanticsNode().boundsInRoot.height
        val initialHeight = rule.onNodeWithTag("calendar_grid").fetchSemanticsNode().boundsInRoot.height
        val recomposer = Recomposer.runningRecomposers.value.single()
        val compositions = recomposer.changeCount
        repeat(4) {
            rule.runOnIdle { drag.dispatchRawDelta(30f) }
            rule.waitForIdle()
        }
        assertEquals(initialHeight - 120f,
            rule.onNodeWithTag("calendar_grid").fetchSemanticsNode().boundsInRoot.height, 1f)
        assertEquals(initialId, day(15).fetchSemanticsNode().id)
        assertTrue("Initial=$initialCellHeight current=" + day(15).fetchSemanticsNode().boundsInRoot,
            day(15).fetchSemanticsNode().boundsInRoot.height >= initialCellHeight)
        assertEquals("Drag pixels must only request layout", compositions, recomposer.changeCount)
        repeat(4) {
            rule.runOnIdle { drag.dispatchRawDelta(-30f) }
            rule.waitForIdle()
        }
        assertEquals(initialHeight, rule.onNodeWithTag("calendar_grid").fetchSemanticsNode().boundsInRoot.height, 1f)
        assertEquals(compositions, recomposer.changeCount)
        day(1).assertIsDisplayed()
        day(30).assertIsDisplayed()
    }

    @Test fun `moving the panel keeps the dots and the size of a single badge`() {
        show()
        val target = hasContentDescription("Día 15, septiembre de 2026", substring = true)
        val holiday = rule.onNode(hasTestTag("holiday_marker") and hasAnyAncestor(target), useUnmergedTree = true)
        val note = rule.onNode(hasTestTag("note_marker") and hasAnyAncestor(target), useUnmergedTree = true)
        holiday.assertHeightIsEqualTo(6.dp)
        note.assertHeightIsEqualTo(21.dp)
        // El feriado sigue siendo un punto (sin etiqueta); una insignia sola ya cabe a su tamaño máximo.
        snap(DayPanelAnchor.Hidden)
        holiday.assertHeightIsEqualTo(6.dp)
        rule.onNode(hasText("Feriado") and hasAnyAncestor(target), useUnmergedTree = true).assertIsNotDisplayed()
        rule.onNode(hasText("Nota") and hasAnyAncestor(target), useUnmergedTree = true).assertDoesNotExist()
        note.assertHeightIsEqualTo(21.dp)
        assertFalse(holiday.fetchSemanticsNode().boundsInRoot.overlaps(note.fetchSemanticsNode().boundsInRoot))
        snap(DayPanelAnchor.Normal)
        holiday.assertHeightIsEqualTo(6.dp)
        note.assertHeightIsEqualTo(21.dp)
    }

    @Test fun `last week remains fully visible throughout the collapse`() {
        selected.value = LocalDate.of(2026, 10, 10)
        show()
        val firstHeight = day(10, "octubre").fetchSemanticsNode().boundsInRoot.height
        val step = (drag.anchors.positionOf(DayPanelAnchor.Expanded) - drag.offset) / 10f
        repeat(10) {
            rule.runOnIdle { drag.dispatchRawDelta(step) }
            rule.waitForIdle()
            val cell = day(10, "octubre").fetchSemanticsNode().boundsInRoot
            assertTrue("Selected week clipped at step $it: $cell; initial=$firstHeight; offset=${drag.offset}", cell.height >= firstHeight - 1f)
            day(10, "octubre").assertIsDisplayed()
        }
    }

    @Test fun `week follows the finger before release and a reverse gesture restores month`() {
        show()
        val panel = rule.onNodeWithTag("day_panel_controls")
        // Casi todo el recorrido (más el umbral del gesto), sin llegar a soltar.
        val travel = drag.anchors.positionOf(DayPanelAnchor.Expanded) - drag.offset + 30f
        panel.performTouchInput {
            down(Offset(centerX, 20f))
            moveBy(Offset(0f, -travel), 800)
        }
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(DayPanelAnchor.Normal, drag.settledValue) }
        for (date in 13..19) day(date).assertIsDisplayed()
        day(12).assertIsNotDisplayed()
        day(20).assertIsNotDisplayed()
        panel.performTouchInput {
            moveBy(Offset(0f, travel - 40f), 800)
            advanceEventTime(200)
            up()
        }
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(DayPanelAnchor.Normal, drag.settledValue) }
        day(1).assertIsDisplayed()
        day(30).assertIsDisplayed()
    }

    @Test fun `first last and adjacent weeks retain their real dates and markers`() {
        selected.value = LocalDate.of(2026, 9, 1)
        show(initial = DayPanelAnchor.Expanded)
        day(30, "agosto").assertIsDisplayed()
        for (date in 1..5) day(date).assertIsDisplayed()
        day(6).assertIsNotDisplayed()
        rule.runOnIdle { selected.value = LocalDate.of(2026, 9, 30) }
        for (date in 27..30) day(date).assertIsDisplayed()
        for (date in 1..3) day(date, "octubre").assertIsDisplayed()
        day(26).assertIsNotDisplayed()
        day(3, "octubre").performClick().assertIsSelected()
        for (date in 27..30) day(date).assertIsDisplayed()
        rule.runOnIdle { selected.value = LocalDate.of(2026, 10, 10) }
        for (date in 4..10) day(date, "octubre").assertIsDisplayed()
        day(30).assertIsNotDisplayed()
        // Un día marcado fuera de la cuadrícula recoge el mes en su primera semana.
        rule.runOnIdle { selected.value = LocalDate.of(2027, 1, 15) }
        day(30, "agosto").assertIsDisplayed()
        for (date in 1..5) day(date).assertIsDisplayed()
        day(6).assertIsNotDisplayed()
    }

    @Test fun `the week keeps the labels of the month and the height of a six row month`() {
        show(initial = DayPanelAnchor.Hidden, legendFades = true)
        val target = hasContentDescription("Día 15, septiembre de 2026", substring = true)
        val holiday = rule.onNode(hasTestTag("holiday_marker") and hasAnyAncestor(target), useUnmergedTree = true)
        val note = rule.onNode(hasTestTag("note_marker") and hasAnyAncestor(target), useUnmergedTree = true)
        val hiddenHeight = day(15).fetchSemanticsNode().boundsInRoot.height
        holiday.assertHeightIsEqualTo(6.dp)
        note.assertHeightIsEqualTo(21.dp)
        snap(DayPanelAnchor.Expanded)
        for (date in 13..19) day(date).assertIsDisplayed()
        // La semana mide siempre lo que una fila de seis; septiembre ocupa cinco filas más altas.
        assertEquals("La altura de la semana no depende del mes", (hiddenHeight + 4f) * 5 / 6 - 4f,
            day(15).fetchSemanticsNode().boundsInRoot.height, 1f)
        // La semana lleva lo mismo: punto de feriado e insignia grande.
        holiday.assertHeightIsEqualTo(6.dp)
        note.assertHeightIsEqualTo(21.dp)
        // En Normal la insignia conserva su tamaño.
        snap(DayPanelAnchor.Normal)
        holiday.assertHeightIsEqualTo(6.dp)
        note.assertHeightIsEqualTo(21.dp)
    }

    @Test fun `short window and large text keep week legend and panel separated`() {
        show(height = 300, fontScale = 1.8f, initial = DayPanelAnchor.Expanded)
        val calendar = rule.onNodeWithTag("calendar_grid").fetchSemanticsNode().boundsInRoot
        val legend = rule.onNodeWithTag("week_legend").fetchSemanticsNode().boundsInRoot
        val panel = rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot
        assertEquals(122f, calendar.height, 1f)
        assertEquals(calendar.bottom, legend.top, 1f)
        assertEquals(legend.bottom + 4f, panel.top, 1f)
        for (date in 13..19) day(date).assertIsDisplayed()
        day(12).assertIsNotDisplayed()
        day(20).assertIsNotDisplayed()
    }

    @Test fun `dragging an empty day content still collapses the panel and restores the month`() {
        selected.value = LocalDate.of(2026, 9, 16)
        show(initial = DayPanelAnchor.Expanded)
        day(16).assertIsDisplayed()
        day(1).assertIsNotDisplayed()
        rule.onNodeWithTag("day_notes_content").performTouchInput {
            swipeDown(startY = height * 0.1f, endY = height * 0.9f, durationMillis = 500)
        }
        rule.waitForIdle()
        rule.runOnIdle { assertNotEquals(DayPanelAnchor.Expanded, drag.settledValue) }
        day(1).assertIsDisplayed()
        day(30).assertIsDisplayed()
        day(16).assertIsSelected()
        assertEquals(LocalDate.of(2026, 9, 16), selected.value)
    }
}
