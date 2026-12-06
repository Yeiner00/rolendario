package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.yeiner00.rolendario.data.entity.GuardSchedule
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w393dp-h851dp-mdpi")
class GuardSettingsDialogTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `overlapping hours cannot be saved and valid ones are`() {
        var next: LocalTime = LocalTime.of(1, 0)
        var saved: GuardSchedule? = null
        rule.setContent { RolendarioTheme {
            GuardSettingsDialog(GuardSchedule.DEFAULT, onSave = { saved = it }, onDismiss = {},
                pickTime = { _, onPicked -> onPicked(next) })
        } }
        rule.onNodeWithText("Guardia").assertIsDisplayed()
        rule.onNodeWithTag("guard_settings_save").assertIsNotEnabled()
        // Día hasta la 01:00 pisa la noche, que empieza a las 00:00.
        rule.onNodeWithTag("guard_day_end").performClick()
        rule.onNodeWithText("01:00").assertIsDisplayed()
        rule.onNodeWithTag("guard_settings_error").assertIsDisplayed()
        rule.onNodeWithTag("guard_settings_save").assertIsNotEnabled()
        // Si la noche empieza a la 01:00, solo se tocan: se puede guardar.
        rule.onNodeWithTag("guard_night_start").performClick()
        rule.onNodeWithTag("guard_settings_error").assertDoesNotExist()
        rule.onNodeWithTag("guard_settings_save").assertIsEnabled().performClick()
        rule.runOnIdle {
            assertEquals("13:00–01:00", saved!!.day.text)
            assertEquals("01:00–11:00", saved!!.night.text)
            assertNull(saved!!.problem)
        }
    }
}
