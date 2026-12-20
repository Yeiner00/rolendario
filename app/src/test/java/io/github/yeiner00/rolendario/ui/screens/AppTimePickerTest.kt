package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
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

    private fun showOpener(initial: LocalTime, use24: Boolean = true) {
        rule.setContent { CompositionLocalProvider(LocalUse24Hour provides use24) { RolendarioTheme {
            val pickTime = rememberAppTimePicker()
            Button(onClick = { pickTime(initial) { picked = it } }, modifier = Modifier.testTag("open")) { Text("Abrir") }
        } } }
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

    @Test fun twelveHourClockKeepsAfternoonAndOvernightValues() {
        showOpener(LocalTime.of(14, 35), use24 = false)
        rule.onNodeWithText("14").assertDoesNotExist()
        rule.onNodeWithTag("time_picker_confirm").performClick()
        assertEquals(LocalTime.of(14, 35), picked)
        val hours = "23:00–00:00"
        assertEquals("23:00–00:00\u00A0(+1)", hoursLabel(hours, true))
        val label = hoursLabel(hours, false)!!
        // En punto van sin ":00".
        org.junit.Assert.assertTrue(label, label.startsWith("11\u00A0") && label.endsWith("\u00A0(+1)"))
        // El guion va separado de las dos horas y la línea solo se puede partir después de él.
        org.junit.Assert.assertTrue(label, label.contains("\u00A0– 12\u00A0"))
        assertEquals(1, label.count { it == ' ' })
        // Los minutos se quedan solo donde los hay.
        val split = displayHours("08:30–20:00", false)!!
        org.junit.Assert.assertTrue(split, split.startsWith("8:30\u00A0") && split.contains("\u00A0– 8\u00A0"))
        org.junit.Assert.assertNotEquals(displayTime(LocalTime.MIDNIGHT, false), displayTime(LocalTime.NOON, false))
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
