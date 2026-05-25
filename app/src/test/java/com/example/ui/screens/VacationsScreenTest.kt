package com.example.ui.screens

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VacationsScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `options are hidden until calculate is tapped`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        application
            .getSharedPreferences("turnosync_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val viewModel = MainViewModel(application)

        composeTestRule.setContent {
            MyApplicationTheme {
                VacationsScreen(
                    viewModel = viewModel,
                    onNavigateBack = {}
                )
            }
        }

        assertEquals(
            0,
            composeTestRule.onAllNodesWithTag("vacation_option_1")
                .fetchSemanticsNodes()
                .size
        )

        composeTestRule.onNodeWithTag("vacation_calculate_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("vacation_option_1")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        assertEquals(
            1,
            composeTestRule.onAllNodesWithTag("vacation_option_1")
                .fetchSemanticsNodes()
                .size
        )
    }
}
