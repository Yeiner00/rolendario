package io.github.yeiner00.rolendario.ui.screens

import android.app.Application
import android.view.MotionEvent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.ui.theme.MyApplicationTheme
import io.github.yeiner00.rolendario.ui.theme.ThemeMode
import io.github.yeiner00.rolendario.ui.viewmodel.ControlledShiftConfigDao
import io.github.yeiner00.rolendario.ui.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsBackTest {
    @get:Rule val composeTestRule = createComposeRule()
    private val dao = ControlledShiftConfigDao()
    private fun viewModel(): MainViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("settings-cancel", 0)
        prefs.edit().clear().commit()
        return MainViewModel(app, ShiftRepository(dao), prefs, savedStateHandle = androidx.lifecycle.SavedStateHandle())
    }
    private fun open(tag: String) {
        composeTestRule.onNodeWithTag("more_options_button").performClick()
        composeTestRule.onNodeWithTag(tag).performClick()
    }
    private fun outside() {
        composeTestRule.runOnUiThread {
            val dialog = ShadowDialog.getLatestDialog()
            val time = android.os.SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(time, time, action, -100f, -100f, 0)
                try { dialog.window!!.decorView.dispatchTouchEvent(event) } finally { event.recycle() }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test fun `entrar a subpantalla y volver con back interno regresa a la lista`() {
        val vm = viewModel()
        val original = dao.row.value
        composeTestRule.setContent { MyApplicationTheme { MainScreen(vm) } }
        repeat(2) {
            open("settings_button")
            composeTestRule.onNodeWithTag("work_days_input").assertTextContains("8")
            composeTestRule.onNodeWithTag("work_days_input").performTextReplacement("9")
            if (it == 0) composeTestRule.onNodeWithTag("cancel_settings_button").performClick() else outside()
            composeTestRule.onNodeWithTag("settings_dialog").assertDoesNotExist()
        }
        assertEquals(original, dao.row.value)
        assertEquals(0, dao.writes)
    }

    @Test fun `labels cancel and outside discard both fields without writes`() {
        val vm = viewModel()
        val original = dao.row.value
        composeTestRule.setContent { MyApplicationTheme { MainScreen(vm) } }
        repeat(2) {
            open("labels_button")
            composeTestRule.onNodeWithTag("work_label_input").assertTextContains("Trabajo")
            composeTestRule.onNodeWithTag("free_label_input").assertTextContains("Libre")
            composeTestRule.onNodeWithTag("work_label_input").performTextReplacement("Guardia")
            composeTestRule.onNodeWithTag("free_label_input").performTextReplacement("Descanso")
            if (it == 0) composeTestRule.onNodeWithTag("cancel_settings_button").performClick() else outside()
            composeTestRule.onNodeWithTag("settings_dialog").assertDoesNotExist()
        }
        assertEquals(original, dao.row.value)
        assertEquals(0, dao.writes)
    }

    @Test fun `theme cancel and outside discard the selected theme`() {
        val vm = viewModel()
        composeTestRule.setContent { MyApplicationTheme { MainScreen(vm) } }
        repeat(2) {
            open("themes_button")
            composeTestRule.onNodeWithTag("theme_choices").performScrollToNode(hasTestTag(ThemeMode.DEFAULT.testTag))
            composeTestRule.onNodeWithTag(ThemeMode.DEFAULT.testTag).assertIsSelected()
            composeTestRule.onNodeWithTag("theme_choices").performScrollToNode(hasTestTag(ThemeMode.LIGHT.testTag))
            composeTestRule.onNodeWithTag(ThemeMode.LIGHT.testTag).performClick()
            assertEquals(ThemeMode.DEFAULT, vm.themeMode.value)
            if (it == 0) composeTestRule.onNodeWithTag("close_theme_picker").performClick() else outside()
            composeTestRule.onNodeWithTag("theme_picker").assertDoesNotExist()
        }
        assertEquals(ThemeMode.DEFAULT, vm.themeMode.value)
    }
}
