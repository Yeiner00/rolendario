package com.example.ui.screens

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import com.example.data.entity.ShiftConfig
import com.example.data.entity.UserEvent
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
                val grids = composeTestRule.onAllNodesWithTag("calendar_grid").fetchSemanticsNodes()
                if (grids.size < 1) return@waitUntil false
                composeTestRule.onNodeWithTag("month_pager").fetchSemanticsNode()
                composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode()
                true
            } catch (e: AssertionError) {
                false
            }
        }
        // HorizontalPager with beyondViewportPageCount=1 composes 3 grids; assert at least 1.
        assertTrue(
            composeTestRule.onAllNodesWithTag("calendar_grid").fetchSemanticsNodes().size >= 1
        )
        composeTestRule.onNodeWithTag("month_pager").assertIsDisplayed()
        composeTestRule.onNodeWithTag("day_detail_panel").assertIsDisplayed()
    }

    @Test
    fun `swipe left advances one month`() {
        val application = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        application.getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val viewModel = com.example.ui.viewmodel.MainViewModel(application)
        val start = viewModel.currentMonth.value
        composeTestRule.setContent { com.example.ui.theme.MyApplicationTheme { MainScreen(viewModel = viewModel, onNavigateToSettings = {}, onNavigateToCalculator = {}) } }
        composeTestRule.waitUntil(timeoutMillis = 5_000) { try { composeTestRule.onNodeWithTag("month_pager").fetchSemanticsNode(); true } catch (e: AssertionError) { false } }
        composeTestRule.onNodeWithTag("month_pager").performTouchInput { swipeLeft() }
        composeTestRule.waitUntil(timeoutMillis = 5_000) { viewModel.currentMonth.value == start.plusMonths(1) }
    }

    @Test
    fun `drag panel up expands it`() {
        val application = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        application.getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val viewModel = com.example.ui.viewmodel.MainViewModel(application)
        composeTestRule.setContent { MyApplicationTheme { MainScreen(viewModel = viewModel, onNavigateToSettings = {}, onNavigateToCalculator = {}) } }
        composeTestRule.waitUntil(timeoutMillis = 5_000) { try { composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode(); true } catch (e: AssertionError) { false } }
        composeTestRule.waitForIdle()
        val startH = composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
        composeTestRule.onNodeWithTag("day_detail_panel").performTouchInput { swipeUp(startY = bottom, endY = top, durationMillis = 500) }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            try {
                val h = composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
                h > startH + 10f
            } catch (e: AssertionError) { false }
        }
    }

    @Test
    fun `hidden panel shows only pull tab`() {
        val application = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        application.getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val viewModel = com.example.ui.viewmodel.MainViewModel(application)
        composeTestRule.setContent { MyApplicationTheme { MainScreen(viewModel = viewModel, onNavigateToSettings = {}, onNavigateToCalculator = {}) } }
        composeTestRule.waitUntil(timeoutMillis = 5_000) { try { composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode(); true } catch (e: AssertionError) { false } }
        composeTestRule.onNodeWithTag("day_detail_panel").performTouchInput { swipeDown(startY = centerY, endY = bottom, durationMillis = 500) }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            try { composeTestRule.onNodeWithTag("day_panel_handle").fetchSemanticsNode(); true }
            catch (e: AssertionError) { false }
        }
        // Solo la pestaña: la tarjeta completa no debe estar compuesta (ni recortada).
        assertTrue(
            composeTestRule.onAllNodesWithTag("day_detail_panel").fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithTag("day_panel_handle").assertIsDisplayed()
    }

    @Test
    fun `tap day keeps panel height stable`() {
        val application = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        application.getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val viewModel = com.example.ui.viewmodel.MainViewModel(application)
        composeTestRule.setContent { MyApplicationTheme { MainScreen(viewModel = viewModel, onNavigateToSettings = {}, onNavigateToCalculator = {}) } }
        composeTestRule.waitUntil(timeoutMillis = 5_000) { try { composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode(); true } catch (e: AssertionError) { false } }
        val h1 = composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
        viewModel.selectDate(LocalDate.now().plusDays(3))
        composeTestRule.waitForIdle()
        val h2 = composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
        assertEquals(h1, h2, 1f)
    }
}
