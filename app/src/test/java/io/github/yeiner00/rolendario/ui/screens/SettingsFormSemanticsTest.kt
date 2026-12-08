package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.performScrollTo
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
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
            .getSharedPreferences("rolendario_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        val viewModel = MainViewModel(application, savedStateHandle = androidx.lifecycle.SavedStateHandle())
        composeTestRule.setContent {
            RolendarioTheme {
                MainScreen(viewModel = viewModel)
            }
        }
        composeTestRule.onNodeWithTag("more_options_button").performClick()
        composeTestRule.onNodeWithTag("settings_button").performClick()
        composeTestRule.waitForIdle()
        // Sin deshabilitar el botón: bajar de 1 día muestra el error en línea.
        composeTestRule.setSegmentDays(0, 0)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cycle_error").performScrollTo().assertIsDisplayed()
            .assertTextContains("Cada tramo debe durar entre 1 y 31 días")
        composeTestRule.onNodeWithTag("segment_days_0").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error))
        composeTestRule.onNodeWithTag("save_pattern_button").assertIsNotEnabled()
    }
}
