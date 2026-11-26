package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.theme.MyApplicationTheme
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
        referenceType = ReferenceType.WORK,
        workLabel = "Trabajo",
        freeLabel = "Libre"
    )

    @Test
    fun `day detail panel height does not change with different content`() {
        // Los avisos fijos preceden a las notas sin variar la altura del panel.
        val plainDate = LocalDate.of(2026, 9, 7)
        val holidayDate = LocalDate.of(2026, 5, 1) // Día del Trabajo
        val date = androidx.compose.runtime.mutableStateOf(plainDate)
        composeTestRule.setContent {
            MyApplicationTheme {
                DayDetailPanel(
                    selectedDate = date.value,
                    config = fakeConfig(),
                    modifier = Modifier.height(320.dp),
                    notes = listOf(DayNote("custom", date.value.toString(), "Nota personal", reminderTime = "08:00")),
                )
            }
        }
        composeTestRule.waitForIdle()
        val emptyHeight = composeTestRule
            .onNodeWithTag("day_detail_panel")
            .fetchSemanticsNode().boundsInRoot.height

        for ((fixedDate, fixedTitle) in listOf(
            holidayDate to "Día del Trabajo",
            LocalDate.of(2026, 1, 13) to "Primera quincena"
        )) {
            composeTestRule.runOnUiThread { date.value = fixedDate }
            composeTestRule.waitForIdle()
            val fullHeight = composeTestRule.onNodeWithTag("day_detail_panel")
                .fetchSemanticsNode().boundsInRoot.height
            assertEquals(emptyHeight, fullHeight, 1f)
            val fixedBounds = composeTestRule.onNodeWithText(fixedTitle).fetchSemanticsNode().boundsInRoot
            val noteBounds = composeTestRule.onNodeWithTag("note_custom").fetchSemanticsNode().boundsInRoot
            assertTrue("El aviso fijo debe aparecer encima de la nota", fixedBounds.bottom <= noteBounds.top)
        }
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
        val viewModel = io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel(application, savedStateHandle = androidx.lifecycle.SavedStateHandle())

        composeTestRule.setContent {
            MyApplicationTheme {
                MainScreen(
                    viewModel = viewModel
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
        fun assertBoundedGrids() {
            composeTestRule.waitForIdle()
            val gridCount = composeTestRule.onAllNodesWithTag("calendar_grid").fetchSemanticsNodes().size
            assertTrue("Calendarios compuestos en reposo: $gridCount; presupuesto: 1..2", gridCount in 1..2)
            composeTestRule.onNodeWithTag("month_pager").assertIsDisplayed()
            composeTestRule.onNodeWithTag("day_detail_panel").assertIsDisplayed()
        }

        val initialMonth = viewModel.currentMonth.value
        assertBoundedGrids()
        repeat(2) { index ->
            composeTestRule.onNodeWithTag("month_pager").performTouchInput { swipeLeft() }
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                viewModel.currentMonth.value == initialMonth.plusMonths(index + 1L)
            }
            assertBoundedGrids()
        }
        composeTestRule.runOnIdle { viewModel.selectMonth(initialMonth) }
        composeTestRule.waitForIdle()
        assertEquals(initialMonth, viewModel.currentMonth.value)
        assertBoundedGrids()
    }

    @Test
    fun `swipe left advances one month`() {
        val application = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        application.getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val viewModel = io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel(application, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        val start = viewModel.currentMonth.value
        composeTestRule.setContent { io.github.yeiner00.rolendario.ui.theme.MyApplicationTheme { MainScreen(viewModel = viewModel) } }
        composeTestRule.waitUntil(timeoutMillis = 5_000) { try { composeTestRule.onNodeWithTag("month_pager").fetchSemanticsNode(); true } catch (e: AssertionError) { false } }
        composeTestRule.onNodeWithTag("month_pager").performTouchInput { swipeLeft() }
        composeTestRule.waitUntil(timeoutMillis = 5_000) { viewModel.currentMonth.value == start.plusMonths(1) }
    }

    @Test
    fun `drag panel up expands it`() {
        val application = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        application.getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val viewModel = io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel(application, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        composeTestRule.setContent { MyApplicationTheme { MainScreen(viewModel = viewModel) } }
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
        val viewModel = io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel(application, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        composeTestRule.setContent { MyApplicationTheme { MainScreen(viewModel = viewModel) } }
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
        val viewModel = io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel(application, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        composeTestRule.setContent { MyApplicationTheme { MainScreen(viewModel = viewModel) } }
        composeTestRule.waitUntil(timeoutMillis = 5_000) { try { composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode(); true } catch (e: AssertionError) { false } }
        val h1 = composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
        viewModel.selectDate(LocalDate.now().plusDays(3))
        composeTestRule.waitForIdle()
        val h2 = composeTestRule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().boundsInRoot.height
        assertEquals(h1, h2, 1f)
    }
}
