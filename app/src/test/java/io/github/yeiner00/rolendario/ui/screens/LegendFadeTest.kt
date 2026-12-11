package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
class LegendFadeTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `legend stays until Normal and is gone 60 percent of the way to Expanded`() {
        assertEquals(1f, legendVisibilityFor(offset = 48f, normalPx = 320f, expandedPx = 620f), 0f)
        assertEquals(1f, legendVisibilityFor(offset = 320f, normalPx = 320f, expandedPx = 620f), 0f)
        assertEquals(0.5f, legendVisibilityFor(offset = 410f, normalPx = 320f, expandedPx = 620f), 0.001f)
        assertEquals(0f, legendVisibilityFor(offset = 500f, normalPx = 320f, expandedPx = 620f), 0f)
        assertEquals(0f, legendVisibilityFor(offset = 620f, normalPx = 320f, expandedPx = 620f), 0f)
        // Sin anclas o sin Normal (ventanas muy bajas) no se apaga.
        assertEquals(1f, legendVisibilityFor(offset = Float.NaN, normalPx = 320f, expandedPx = 620f), 0f)
        assertEquals(1f, legendVisibilityFor(offset = 500f, normalPx = Float.NaN, expandedPx = 620f), 0f)
    }

    @Test fun `fading legend gives its height to the calendar and the panel stays put`() {
        val visibility = mutableFloatStateOf(1f)
        rule.setContent { RolendarioTheme {
            CalendarPanelLayout(
                modifier = Modifier.fillMaxSize(),
                calendar = { Box(Modifier.fillMaxSize().testTag("calendar")) },
                legend = { Box(Modifier.height(40.dp).testTag("legend")) },
                panel = { Box(Modifier.height(300.dp).testTag("panel")) },
                legendVisibility = { visibility.floatValue }
            )
        } }
        fun calendarHeight() = rule.onNodeWithTag("calendar").getUnclippedBoundsInRoot().let { it.bottom - it.top }
        val calendarFull = calendarHeight()
        val panelTop = rule.onNodeWithTag("panel").getUnclippedBoundsInRoot().top
        rule.onNodeWithTag("legend").assertIsDisplayed()

        rule.runOnIdle { visibility.floatValue = 0f }
        rule.onNodeWithTag("legend").assertIsNotDisplayed()
        // Los 40 dp de la leyenda y sus 4 dp de separación pasan al calendario.
        assertEquals((calendarFull + 44.dp).value, calendarHeight().value, 1f)
        assertEquals(panelTop.value, rule.onNodeWithTag("panel").getUnclippedBoundsInRoot().top.value, 1f)
    }
}
