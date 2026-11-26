package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import io.github.yeiner00.rolendario.ui.theme.MyApplicationTheme
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsFormSemanticsTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `error de dias trabajados es visible y etiquetado`() {
        val application = androidx.test.core.app.ApplicationProvider
            .getApplicationContext<android.app.Application>()
        application
            .getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val viewModel = MainViewModel(application, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        composeTestRule.setContent {
            MyApplicationTheme {
                MainScreen(viewModel = viewModel)
            }
        }
        composeTestRule.onNodeWithTag("more_options_button").performClick()
        composeTestRule.onNodeWithTag("settings_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("work_days_input").performTextClearance()
        composeTestRule.onNodeWithTag("work_days_input").performTextInput("0")
        composeTestRule.waitForIdle()
        // useUnmergedTree: el TextField fusiona la semántica del supportingText.
        composeTestRule.onNodeWithTag("work_days_error", useUnmergedTree = true).assertIsDisplayed()
    }
}
