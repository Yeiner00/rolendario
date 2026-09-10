package com.example.ui.screens

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HeaderStabilityTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private fun setUpMain(): com.example.ui.viewmodel.MainViewModel {
        val application = androidx.test.core.app.ApplicationProvider
            .getApplicationContext<android.app.Application>()
        application.getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        val viewModel = com.example.ui.viewmodel.MainViewModel(application)
        composeTestRule.setContent {
            MyApplicationTheme { MainScreen(viewModel = viewModel, onNavigateToSettings = {}) }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            try { composeTestRule.onNodeWithTag("month_pager").fetchSemanticsNode(); true }
            catch (e: AssertionError) { false }
        }
        return viewModel
    }

    @Test
    fun `today button is always present disabled in current month enabled outside`() {
        val viewModel = setUpMain()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_button").assertIsDisplayed().assertIsNotEnabled()
        viewModel.selectMonth(YearMonth.now().minusMonths(2))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("today_button").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun `year x position does not move between short and long month names`() {
        val viewModel = setUpMain()
        viewModel.selectMonth(YearMonth.of(2026, 5))
        composeTestRule.waitForIdle()
        val xMayo = composeTestRule.onNodeWithTag("header_year", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.left
        viewModel.selectMonth(YearMonth.of(2026, 9))
        composeTestRule.waitForIdle()
        val xSep = composeTestRule.onNodeWithTag("header_year", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.left
        assertEquals(xMayo, xSep, 1f)
    }
}
