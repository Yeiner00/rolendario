package com.example.ui.screens

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.data.entity.ShiftConfig
import com.example.data.entity.UserEvent
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainScreenCalendarStabilityTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private fun fakeConfig() = ShiftConfig(
        workDays = 8,
        freeDays = 8,
        referenceDate = "2026-05-19",
        referenceType = "WORK",
        workColorArgb = 0xFF1B5E20.toInt(),
        freeColorArgb = 0xFFFFAB91.toInt(),
        workLabel = "Trabajo",
        freeLabel = "Libre",
        showPayDates = true,
        payDateIndicatorStyle = "DOT"
    )

    @Test
    fun `day detail panel height does not change with different content`() {
        val date = LocalDate.of(2026, 9, 7)
        val emptyIndex = CalendarDateIndex(
            payDateLabelsByDate = emptyMap(),
            localEventsByDate = emptyMap(),
            googleEventsByDate = emptyMap(),
            paydayDates = emptySet(),
            localEventDates = emptySet(),
            googleEventDates = emptySet()
        )
        val fullEvents = List(5) { i ->
            UserEvent(
                id = i,
                title = "Evento $i",
                description = "Descripción larga $i para forzar tarjeta más alta ".repeat(3),
                date = date.toString(),
                time = "10:0$i",
                reminderMinutes = -1
            )
        }
        val fullIndex = CalendarDateIndex(
            payDateLabelsByDate = emptyMap(),
            localEventsByDate = mapOf(date.toString() to fullEvents),
            googleEventsByDate = emptyMap(),
            paydayDates = emptySet(),
            localEventDates = setOf(date.toString()),
            googleEventDates = emptySet()
        )

        val showFull = androidx.compose.runtime.mutableStateOf(false)
        composeTestRule.setContent {
            MyApplicationTheme {
                DayDetailPanel(
                    selectedDate = date,
                    config = fakeConfig(),
                    dateIndex = if (showFull.value) fullIndex else emptyIndex,
                    onDeleteEvent = {},
                    onRequestClose = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        val emptyHeight = composeTestRule
            .onNodeWithTag("day_detail_panel")
            .fetchSemanticsNode().boundsInRoot.height

        // Tarjeta con mucha info (misma composición, recomposición).
        composeTestRule.runOnUiThread { showFull.value = true }
        composeTestRule.waitForIdle()
        val fullHeight = composeTestRule
            .onNodeWithTag("day_detail_panel")
            .fetchSemanticsNode().boundsInRoot.height

        // Altura fija: el scroll interno absorbe la diferencia, el calendario no brinca.
        assertEquals(emptyHeight, fullHeight, 1f)
    }

    @Test
    fun `calendar grid has test tag for stability regression`() {
        val application = androidx.test.core.app.ApplicationProvider
            .getApplicationContext<android.app.Application>()
        application
            .getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val viewModel = com.example.ui.viewmodel.MainViewModel(application)

        composeTestRule.setContent {
            MyApplicationTheme {
                MainScreen(
                    viewModel = viewModel,
                    onNavigateToSettings = {},
                    onNavigateToCalculator = {}
                )
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            try {
                composeTestRule.onNodeWithTag("calendar_grid").fetchSemanticsNode()
                composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode()
                true
            } catch (e: AssertionError) {
                false
            }
        }
    }
}
