package com.example.ui.screens

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsBackTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `entrar a subpantalla y volver con back interno regresa a la lista`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        app.getSharedPreferences("turnosync_prefs", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val vm = com.example.ui.viewmodel.MainViewModel(app)
        composeTestRule.setContent { MyApplicationTheme { SettingsScreen(viewModel = vm, onNavigateBack = {}) } }
        composeTestRule.waitForIdle()
        // Abre la primera tarjeta (rol). El tag exacto existe: config_card_shift_config.
        composeTestRule.onNodeWithTag("config_card_shift_config").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("work_days_input").assertExists()
        // Back interno vuelve a la lista sin salir de Ajustes.
        composeTestRule.onNodeWithTag("back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("config_card_shift_config").assertExists()
        assertTrue(true)
    }
}
