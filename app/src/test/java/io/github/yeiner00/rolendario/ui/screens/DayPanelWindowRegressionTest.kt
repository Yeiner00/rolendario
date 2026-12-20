package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import io.github.yeiner00.rolendario.ui.viewmodel.NoteListState
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp")
class DayPanelWindowRegressionTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var drag: AnchoredDraggableState<DayPanelAnchor>
    private var touchSlop = 0f

    private fun showPanel(
        height: Int,
        initial: DayPanelAnchor,
        fontScale: Float = 1f,
        width: Int = 360,
        notes: List<DayNote> = emptyList(),
        selectedDate: LocalDate = LocalDate.of(2026, 9, 15)
    ) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                RolendarioTheme {
                    touchSlop = LocalViewConfiguration.current.touchSlop
                    drag = remember(initial) {
                        AnchoredDraggableState(initial)
                    }
                    Box(Modifier.width(width.dp).height(height.dp)) {
                        DayPanelSection(height.dp, drag, rememberCoroutineScope(),
                            selectedDate, ShiftConfig.DEFAULT,
                            drag.settledValue == DayPanelAnchor.Expanded,
                            notesOn = { NoteListState(it, notes, loading = false) })
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test fun `limited height keeps the panel following its gesture offset`() {
        showPanel(300, DayPanelAnchor.Normal)
        val before = rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
        rule.runOnIdle {
            assertTrue(drag.anchors.positionOf(DayPanelAnchor.Expanded) <= 300f)
            assertTrue(drag.anchors.positionOf(DayPanelAnchor.Normal) < 300f)
            drag.dispatchRawDelta(32f)
        }
        rule.waitForIdle()
        val after = rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
        assertEquals(before + 32f, after, 1f)
    }

    @Test fun `expanded body swipe down at the top collapses the panel`() {
        showPanel(600, DayPanelAnchor.Expanded, 2f)
        val body = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        assertEquals(0f, body.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value(), .01f)
        val before = drag.offset
        body.performTouchInput { swipe(Offset(centerX, height * .2f), Offset(centerX, height * .8f), 600) }
        rule.waitForIdle()
        rule.runOnIdle {
            assertTrue(drag.offset < before)
            assertNotEquals(DayPanelAnchor.Expanded, drag.settledValue)
        }
    }

    @Test fun `content scroll returns to its start before consuming panel height`() {
        // LazyColumn expone un rango basado en elementos, no una distancia en
        // píxeles. El gesto se calcula con el viewport y supera touch slop.
        val date = LocalDate.of(2026, 9, 16)
        showPanel(300, DayPanelAnchor.Expanded, 2f, 240, notes = List(8) {
            DayNote("scroll_fixture_$it", date.toString(), "Detalle $it para comprobar el desplazamiento.")
        }, selectedDate = date)
        val body = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        val initialRange = body.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("The fixture must have overflowing content", initialRange.maxValue() > 0f)
        body.performTouchInput { swipe(Offset(centerX, height * .8f), Offset(centerX, height * .2f), 1200) }
        rule.waitForIdle()
        val range = body.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("Body must scroll before testing the handoff; max=${range.maxValue()}", range.value() > 0f)
        val before = drag.offset
        val scrollBeforePartialReturn = range.value()
        val partialReturn = touchSlop + body.fetchSemanticsNode().boundsInRoot.height * .15f
        body.performTouchInput {
            down(Offset(centerX, height * .1f))
            moveTo(Offset(centerX, height * .1f + partialReturn), 600)
        }
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(before, drag.offset, .01f) }
        assertTrue(range.value() > 0f)
        assertTrue("The partial return must move content, not just leave the panel still",
            range.value() < scrollBeforePartialReturn)
        body.performTouchInput { up() }
        rule.waitForIdle()
        val remainingBeforeReturn = range.value()
        val viewportHeight = body.fetchSemanticsNode().boundsInRoot.height
        // Comprobar la transferencia con el dedo apoyado: al soltar antes del
        // umbral, el snap puede volver a Expanded aunque el panel sí se movió.
        body.performTouchInput {
            down(Offset(centerX, height * .1f))
            moveTo(Offset(centerX, height * .9f), 600)
        }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals("El contenido debe volver al inicio antes de contraer", 0f, range.value(), .01f)
            assertTrue("El retorno debe contraer el panel; scroll=$remainingBeforeReturn -> ${range.value()}, " +
                "viewport=$viewportHeight, panel=$before -> ${drag.offset}", drag.offset < before)
        }
        body.performTouchInput { up() }
        rule.waitForIdle()
    }

    @Test fun `height smaller than the handle keeps only the hidden anchor`() {
        showPanel(32, DayPanelAnchor.Normal)
        rule.runOnIdle {
            assertEquals(DayPanelAnchor.Hidden, drag.settledValue)
            assertEquals(32f, drag.offset, .01f)
            assertTrue(drag.anchors.positionOf(DayPanelAnchor.Normal).isNaN())
            assertTrue(drag.anchors.positionOf(DayPanelAnchor.Expanded).isNaN())
        }
        val handle = rule.onNodeWithTag("day_panel_handle")
        assertTrue(handle.fetchSemanticsNode().config[SemanticsActions.CustomActions].isEmpty())
        handle.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test fun `window shrink moves the expanded anchor to a reachable height`() {
        val height = mutableStateOf(600.dp)
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                RolendarioTheme {
                    drag = remember(Unit) {
                        AnchoredDraggableState(DayPanelAnchor.Expanded)
                    }
                    Box(Modifier.width(360.dp).height(height.value)) {
                        DayPanelSection(height.value, drag, rememberCoroutineScope(),
                            LocalDate.of(2026, 9, 15), ShiftConfig.DEFAULT, true)
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.runOnIdle { height.value = 200.dp }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(200f, drag.offset, .01f)
            assertEquals(200f, drag.anchors.positionOf(DayPanelAnchor.Expanded), .01f)
        }
        assertEquals(200f, rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height, 1f)
    }

    @Test fun `phone layout reserves calendar and measured legend while panel expands`() {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                RolendarioTheme {
                    drag = remember(Unit) {
                        AnchoredDraggableState(DayPanelAnchor.Expanded)
                    }
                    CalendarPanelLayout(
                        modifier = Modifier.width(360.dp).height(300.dp),
                        calendar = { CalendarDaysGrid(YearMonth.of(2026, 9), LocalDate.of(2026, 9, 15),
                            ShiftConfig.DEFAULT, true, {}, Modifier.fillMaxSize()) },
                        legend = { CalendarColorLegend(ShiftConfig.DEFAULT, Modifier.height(50.dp).testTag("window_legend")) },
                        panel = { DayPanelSection(300.dp, drag, rememberCoroutineScope(),
                            LocalDate.of(2026, 9, 15), ShiftConfig.DEFAULT, true) }
                    )
                }
            }
        }
        rule.waitForIdle()
        val calendar = rule.onNodeWithTag("calendar_grid").fetchSemanticsNode().boundsInRoot
        val legend = rule.onNodeWithTag("window_legend").fetchSemanticsNode().boundsInRoot
        val panel = rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot
        assertTrue(calendar.height >= 123f)
        assertEquals(50f, legend.height, 1f)
        assertEquals(123f, panel.height, 1f)
        assertEquals(calendar.bottom, legend.top, 1f)
        assertEquals(legend.bottom + 4f, panel.top, 1f)
    }
}
