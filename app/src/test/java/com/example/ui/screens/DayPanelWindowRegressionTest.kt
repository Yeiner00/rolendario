package com.example.ui.screens

import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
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
import java.time.YearMonth

@Suppress("DEPRECATION")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class DayPanelWindowRegressionTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var drag: AnchoredDraggableState<DayPanelAnchor>

    private fun showPanel(height: Int, initial: DayPanelAnchor, fontScale: Float = 1f, width: Int = 360) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                MyApplicationTheme {
                    drag = remember(initial) {
                        AnchoredDraggableState(initial, { it * .5f }, { 100f }, tween(150), exponentialDecay())
                    }
                    Box(Modifier.width(width.dp).height(height.dp)) {
                        DayPanelSection(height.dp, drag, rememberCoroutineScope(),
                            LocalDate.of(2026, 9, 15), ShiftConfig.DEFAULT,
                            drag.settledValue == DayPanelAnchor.Expanded)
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
        showPanel(200, DayPanelAnchor.Expanded, 2f, 240)
        val body = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        val initialRange = body.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("The fixture must have overflowing content", initialRange.maxValue() > 0f)
        body.performTouchInput { swipe(Offset(centerX, height * .8f), Offset(centerX, height * .2f), 1200) }
        rule.waitForIdle()
        val range = body.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("Body must scroll before testing the handoff; max=${range.maxValue()}", range.value() > 0f)
        val before = drag.offset
        val partialReturn = minOf(24f, range.value() / 4f)
        body.performTouchInput { swipe(Offset(centerX, height * .3f), Offset(centerX, height * .3f + partialReturn), 600) }
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(before, drag.offset, .01f) }
        assertTrue(range.value() > 0f)
        body.performTouchInput { swipe(Offset(centerX, height * .1f), Offset(centerX, height * .9f), 600) }
        rule.waitForIdle()
        rule.runOnIdle { assertTrue(drag.offset < before) }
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
                MyApplicationTheme {
                    drag = remember(Unit) {
                        AnchoredDraggableState(DayPanelAnchor.Expanded, { it * .5f }, { 100f }, tween(150), exponentialDecay())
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
                MyApplicationTheme {
                    drag = remember(Unit) {
                        AnchoredDraggableState(DayPanelAnchor.Expanded, { it * .5f }, { 100f }, tween(150), exponentialDecay())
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
