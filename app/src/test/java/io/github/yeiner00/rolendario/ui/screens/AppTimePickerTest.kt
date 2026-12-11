package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
@Config(sdk = [36], qualifiers = "+w393dp-h851dp-mdpi")
class AppTimePickerTest {
    @get:Rule val rule = createComposeRule()

    private var picked: LocalTime? = null

    private fun showOpener(initial: LocalTime) {
        rule.setContent { RolendarioTheme {
            val pickTime = rememberAppTimePicker()
            Button(onClick = { pickTime(initial) { picked = it } }, modifier = Modifier.testTag("open")) { Text("Abrir") }
        } }
        rule.onNodeWithTag("open").performClick()
    }

    @Test fun `confirming returns the shown time and closes`() {
        showOpener(LocalTime.of(14, 35))
        rule.onNodeWithText("Selecciona la hora").assertExists()
        // Reloj de 24 h con la hora y los minutos de partida.
        rule.onNodeWithText("14").assertExists()
        rule.onNodeWithText("35").assertExists()
        rule.onNodeWithTag("time_picker_confirm").performClick()
        assertEquals(LocalTime.of(14, 35), picked)
        rule.onNodeWithTag("time_picker_confirm").assertDoesNotExist()
    }

    @Test fun `cancelling returns nothing and the picker opens again`() {
        showOpener(LocalTime.of(8, 0))
        rule.onNodeWithTag("time_picker_cancel").performClick()
        assertNull(picked)
        rule.onNodeWithTag("time_picker_cancel").assertDoesNotExist()

        rule.onNodeWithTag("open").performClick()
        rule.onNodeWithTag("time_picker_confirm").performClick()
        assertEquals(LocalTime.of(8, 0), picked)
    }
}
