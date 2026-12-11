package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
class CalendarWeekMeasurementTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `clipped weeks stay composed but are not measured during collapse and reversal`() {
        val measured = IntArray(6)
        val drag = AnchoredDraggableState(DayPanelAnchor.Normal).apply {
            updateAnchors(DraggableAnchors {
                DayPanelAnchor.Normal at 0f
                DayPanelAnchor.Expanded at 300f
            })
        }
        rule.setContent {
            CalendarWeekRows(2, drag, true, Modifier.width(360.dp).layout { measurable, constraints ->
                val height = (420f - drag.offset).roundToInt()
                val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }) {
                repeat(6) { row ->
                    Row(Modifier.fillMaxWidth().testTag("week_$row").layout { measurable, constraints ->
                        measured[row]++
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    }) {
                        repeat(7) { Box(Modifier.weight(1f).fillMaxSize()) }
                    }
                }
            }
        }
        rule.waitForIdle()
        val identities = (0..5).map { rule.onNodeWithTag("week_$it").fetchSemanticsNode().id }
        assertTrue(measured.all { it > 0 })
        val recomposer = Recomposer.runningRecomposers.value.single()
        val compositions = recomposer.changeCount
        rule.runOnIdle { measured.fill(0); drag.dispatchRawDelta(300f) }
        rule.waitForIdle()
        assertTrue("Selected week must be measured", measured[2] > 0)
        for (row in listOf(0, 1, 3, 4, 5)) {
            assertEquals("Offscreen week $row must not be measured", 0, measured[row])
            rule.onNodeWithTag("week_$row").assertIsNotDisplayed()
        }
        rule.onNodeWithTag("week_2").assertIsDisplayed()
        assertEquals(compositions, recomposer.changeCount)
        rule.runOnIdle { measured.fill(0); drag.dispatchRawDelta(-300f) }
        rule.waitForIdle()
        // Rows may reuse their valid measurement from the initial month.
        for (row in 0..5) rule.onNodeWithTag("week_$row").assertIsDisplayed()
        assertEquals(identities, (0..5).map { rule.onNodeWithTag("week_$it").fetchSemanticsNode().id })
        assertEquals(compositions, recomposer.changeCount)
    }
}
