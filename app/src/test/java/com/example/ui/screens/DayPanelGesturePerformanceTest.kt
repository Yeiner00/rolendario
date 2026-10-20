package com.example.ui.screens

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
import androidx.compose.ui.semantics.SemanticsActions
import android.provider.Settings
import android.app.Application
import androidx.test.core.app.ApplicationProvider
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
                        AnchoredDraggableState(initial)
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

    @Test
    fun `slow release snaps to the anchor on its side of the midpoint`() {
        showPanel(1f, 800)
        val gap = drag.anchors.positionOf(DayPanelAnchor.Expanded) - drag.anchors.positionOf(DayPanelAnchor.Normal)
        assertTrue(gap > 64f)
        fun dragSlowly(distance: Float) {
            rule.onNodeWithTag("day_panel_controls").performTouchInput {
                down(center)
                moveTo(Offset(centerX, centerY - distance), 800)
                advanceEventTime(200)
                up()
            }
            rule.waitForIdle()
        }
        dragSlowly(gap * .3f)
        rule.runOnIdle { assertEquals(DayPanelAnchor.Normal, drag.settledValue) }
        dragSlowly(gap * .8f)
        rule.runOnIdle { assertEquals(DayPanelAnchor.Expanded, drag.settledValue) }
    }

    @Test
    fun `reduced motion accessibility expansion settles without a timed tween`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        showPanel(1f, 800)
        val action = rule.onNodeWithTag("day_panel_controls").fetchSemanticsNode()
            .config[SemanticsActions.CustomActions].single { it.label == "Ampliar detalle del día" }
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { assertTrue(action.action()) }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnUiThread { assertEquals(DayPanelAnchor.Expanded, drag.settledValue) }
        rule.mainClock.autoAdvance = true
    }
}
