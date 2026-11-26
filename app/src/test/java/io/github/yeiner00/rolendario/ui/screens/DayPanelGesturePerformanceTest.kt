package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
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
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import io.github.yeiner00.rolendario.ui.theme.MyApplicationTheme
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

    private fun showPanel(
        density: Float,
        height: Int,
        initial: DayPanelAnchor = DayPanelAnchor.Normal,
        selectedDate: LocalDate = LocalDate.of(2026, 9, 10)
    ) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density)) {
                MyApplicationTheme {
                    drag = remember(initial) {
                        AnchoredDraggableState(initial)
                    }
                    DayPanelSection(height.dp, drag, rememberCoroutineScope(),
                        selectedDate, ShiftConfig.DEFAULT, false)
                }
            }
        }
        rule.waitForIdle()
    }

    private fun assertDetailsDuringOpening(date: LocalDate, dateText: String, status: String) {
        showPanel(1f, 800, DayPanelAnchor.Hidden, date)
        rule.onNodeWithTag("day_detail_panel").assertDoesNotExist()
        val handle = rule.onNodeWithTag("day_panel_handle")
        handle.performTouchInput {
            down(center)
            moveBy(Offset(0f, -140f), 800)
        }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals("The finger has not been released", DayPanelAnchor.Hidden, drag.settledValue)
            val midpoint = (drag.anchors.positionOf(DayPanelAnchor.Hidden) +
                drag.anchors.positionOf(DayPanelAnchor.Normal)) / 2f
            assertTrue("Content must appear before the snap threshold", drag.offset < midpoint)
            assertTrue(drag.offset > drag.anchors.positionOf(DayPanelAnchor.Hidden))
        }
        rule.onNodeWithText(dateText, substring = true).assertIsDisplayed()
        rule.onNodeWithTag("add_day_note").assertIsDisplayed()
        rule.onNodeWithText(status).assertDoesNotExist()
        handle.performTouchInput {
            moveBy(Offset(0f, -100f), 800)
            advanceEventTime(200)
            up()
        }
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(DayPanelAnchor.Normal, drag.settledValue) }
        rule.onNodeWithText(dateText, substring = true).assertIsDisplayed()
        rule.onNodeWithTag("add_day_note").assertIsDisplayed()
        rule.onNodeWithText(status).assertDoesNotExist()
    }

    @Test
    fun `work date and badge appear while opening with the finger still down`() {
        assertDetailsDuringOpening(LocalDate.of(2026, 5, 19), "19 de mayo", "TRABAJO")
    }

    @Test
    fun `free date and badge appear while opening with the finger still down`() {
        assertDetailsDuringOpening(LocalDate.of(2026, 5, 27), "27 de mayo", "LIBRE")
    }

    @Test
    fun `opening from hidden only recomposes when content becomes visible`() {
        showPanel(1f, 800, DayPanelAnchor.Hidden)
        rule.runOnIdle { drag.dispatchRawDelta(120f) }
        rule.waitForIdle()
        rule.onNodeWithTag("day_detail_panel").assertIsDisplayed()
        val recomposer = Recomposer.runningRecomposers.value.single()
        val beforeCompositions = recomposer.changeCount
        val beforeHeight = rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
        repeat(6) {
            rule.runOnIdle { drag.dispatchRawDelta(5f) }
            rule.waitForIdle()
        }
        assertEquals(beforeHeight + 30f,
            rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height, 1f)
        assertEquals("Opening frames must require layout only", beforeCompositions, recomposer.changeCount)
    }

    @Test
    fun `returning to hidden removes details before the finger is released`() {
        showPanel(1f, 800)
        val controls = rule.onNodeWithTag("day_panel_controls")
        controls.performTouchInput {
            down(Offset(centerX, 20f))
            moveBy(Offset(0f, 160f), 800)
        }
        rule.waitForIdle()
        rule.onNodeWithTag("day_detail_panel").assertIsDisplayed()
        controls.performTouchInput { moveBy(Offset(0f, 200f), 800) }
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(DayPanelAnchor.Normal, drag.settledValue)
            assertEquals(drag.anchors.positionOf(DayPanelAnchor.Hidden), drag.offset, .01f)
        }
        rule.onNodeWithTag("day_detail_panel").assertDoesNotExist()
        controls.performTouchInput {
            advanceEventTime(200)
            up()
        }
        rule.waitForIdle()
        rule.onNodeWithTag("day_panel_handle").assertHasNoClickAction()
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
