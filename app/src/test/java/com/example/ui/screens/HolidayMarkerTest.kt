package com.example.ui.screens

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import com.example.data.entity.ReferenceType
import com.example.data.entity.ShiftConfig
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HolidayMarkerTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `mayo muestra marcadores de feriado`() {
        val config = ShiftConfig(
            workDays = 8, freeDays = 8, referenceDate = "2026-05-19",
            referenceType = ReferenceType.WORK, workLabel = "Trabajo", freeLabel = "Libre"
        )
        composeTestRule.setContent {
            MyApplicationTheme {
                CalendarDaysGrid(
                    currentMonth = YearMonth.of(2026, 5),
                    selectedDate = LocalDate.of(2026, 5, 1),
                    config = config, isExpanded = false, onDayClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        // useUnmergedTree: la celda tiene clickable (fusiona semántica hija).
        val markers = composeTestRule.onAllNodesWithTag("holiday_marker", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(markers.size >= 1) // 1.º de mayo: Día del Trabajo
    }
}
