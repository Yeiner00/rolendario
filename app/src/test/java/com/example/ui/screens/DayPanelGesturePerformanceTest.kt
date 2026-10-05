package com.example.ui.screens

import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.entity.ShiftConfig
import com.example.ui.calendar.DayPanelAnchor
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@Suppress("DEPRECATION")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DayPanelGesturePerformanceTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var drag: AnchoredDraggableState<DayPanelAnchor>

    private fun showPanel(density: Float, height: Int, initial: DayPanelAnchor = DayPanelAnchor.Normal) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density)) {
                MyApplicationTheme {
                    drag = remember(initial) {
                        AnchoredDraggableState(initial, { it * 0.5f },
                            { 100f }, tween(150), exponentialDecay())
                    }
                    DayPanelSection(height.dp, drag, rememberCoroutineScope(),
                        LocalDate.of(2026, 9, 10), ShiftConfig.DEFAULT, false)
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `continuous offset changes resize panel without recomposition`() {
        showPanel(1f, 800)
        val beforeHeight = rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
        val recomposer = Recomposer.runningRecomposers.value.single()
        val beforeCompositions = recomposer.changeCount
        repeat(6) {
            rule.runOnIdle { drag.dispatchRawDelta(5f) }
            rule.waitForIdle()
        }
        val afterHeight = rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
        assertEquals(beforeHeight + 30f, afterHeight, 1f)
        assertEquals("A drag frame must require layout only", beforeCompositions, recomposer.changeCount)
    }

    @Test
    fun `hidden handle only opens by dragging and has no button action`() {
        showPanel(1f, 800, DayPanelAnchor.Hidden)
        val handle = rule.onNodeWithTag("day_panel_handle")
        handle.assertHasNoClickAction()
        handle.performTouchInput { click() }
        rule.runOnIdle { assertEquals(DayPanelAnchor.Hidden, drag.settledValue) }
        handle.performTouchInput { swipe(center, Offset(centerX, centerY - 400f), 600) }
        rule.waitForIdle()
        rule.runOnIdle { assertTrue(drag.settledValue != DayPanelAnchor.Hidden) }
    }

    @Test
    fun `expanded anchor stays above normal on dense short screens`() {
        showPanel(3f, 400)
        rule.runOnIdle {
            assertTrue(drag.anchors.positionOf(DayPanelAnchor.Expanded) >
                drag.anchors.positionOf(DayPanelAnchor.Normal))
        }
    }
}
