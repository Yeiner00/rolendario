package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.utils.PayDayConfig
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PayMarkerTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private fun fakeConfig() = ShiftConfig(
        workDays = 8, freeDays = 8, referenceDate = "2026-05-19",
        referenceType = ReferenceType.WORK, workLabel = "Trabajo", freeLabel = "Libre"
    )

    private fun payMarkers() =
        composeTestRule.onAllNodesWithTag("pay_marker", useUnmergedTree = true).fetchSemanticsNodes()

    @Test
    fun `enero muestra badges de pago`() {
        composeTestRule.setContent {
            RolendarioTheme {
                CalendarDaysGrid(
                    currentMonth = YearMonth.of(2026, 1),
                    selectedDate = LocalDate.of(2026, 1, 15),
                    config = fakeConfig(), isExpanded = false, onDayClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        assertTrue(payMarkers().size >= 3) // 13, 23 y 28 de enero
        for (day in listOf(13, 23, 28)) {
            composeTestRule.onNode(hasContentDescription("Día $day, enero de 2026", substring = true), useUnmergedTree = true)
                .assert(hasAnyDescendant(hasTestTag("pay_marker")))
        }
        composeTestRule.onNode(hasContentDescription("Día 15, enero de 2026", substring = true), useUnmergedTree = true)
            .assert(!hasAnyDescendant(hasTestTag("pay_marker")))
    }

    @Test
    fun `dia normal no muestra badge`() {
        composeTestRule.setContent {
            RolendarioTheme {
                CalendarDaysGrid(
                    currentMonth = YearMonth.of(2026, 9),
                    selectedDate = LocalDate.of(2026, 9, 7),
                    config = fakeConfig(), isExpanded = false, onDayClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        // Setiembre: 14 y 28 sí tienen badge; el día 7 seleccionado, no.
        assertTrue(payMarkers().size == 2)
        for (day in listOf(14, 28)) {
            composeTestRule.onNode(hasContentDescription("Día $day, septiembre de 2026", substring = true), useUnmergedTree = true)
                .assert(hasAnyDescendant(hasTestTag("pay_marker")))
        }
        composeTestRule.onNode(hasContentDescription("Día 7, septiembre de 2026", substring = true), useUnmergedTree = true)
            .assert(!hasAnyDescendant(hasTestTag("pay_marker")))
    }

    @Test
    fun `detalle muestra tarjeta de pago`() {
        composeTestRule.setContent {
            RolendarioTheme {
                DayDetailPanel(
                    selectedDate = LocalDate.of(2026, 1, 13),
                    config = fakeConfig(),
                    modifier = Modifier.height(320.dp),
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Pago de salario").assertIsDisplayed()
        composeTestRule.onNodeWithText("Primera quincena").assertIsDisplayed()
    }

    @Test
    fun `detalle sin pago no muestra tarjeta`() {
        composeTestRule.setContent {
            RolendarioTheme {
                DayDetailPanel(
                    selectedDate = LocalDate.of(2026, 9, 7),
                    config = fakeConfig(),
                    modifier = Modifier.height(320.dp),
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithTag("pay_card", useUnmergedTree = true).fetchSemanticsNodes().let {
            assertTrue(it.isEmpty())
        }
    }

    @Test
    fun `desactivar las fechas de pago oculta marcadores y tarjeta`() {
        composeTestRule.setContent {
            RolendarioTheme {
                androidx.compose.foundation.layout.Column {
                    CalendarDaysGrid(
                        currentMonth = YearMonth.of(2026, 1),
                        selectedDate = LocalDate.of(2026, 1, 13),
                        config = fakeConfig(), isExpanded = false, onDayClick = {},
                        showPayDates = false
                    )
                    DayDetailPanel(
                        selectedDate = LocalDate.of(2026, 1, 13),
                        config = fakeConfig(),
                        modifier = Modifier.height(320.dp),
                        showPayDates = false
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        assertTrue(payMarkers().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("pay_card", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithText("No hay nada para hoy").assertIsDisplayed()
    }

    @Test
    fun `un año sin fechas publicadas avisa en el detalle solo si se muestran pagos`() {
        val pendingYear = PayDayConfig.years.last() + 1
        var show by androidx.compose.runtime.mutableStateOf(true)
        composeTestRule.setContent {
            RolendarioTheme {
                DayDetailPanel(
                    selectedDate = LocalDate.of(pendingYear, 3, 3),
                    config = fakeConfig(),
                    modifier = Modifier.height(320.dp),
                    showPayDates = show
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Las fechas de pago de $pendingYear aún no están disponibles.").assertIsDisplayed()
        show = false
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithTag("pay_pending_notice", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `un año publicado no muestra el aviso de fechas pendientes`() {
        composeTestRule.setContent {
            RolendarioTheme {
                DayDetailPanel(
                    selectedDate = LocalDate.of(PayDayConfig.years.last(), 9, 7),
                    config = fakeConfig(),
                    modifier = Modifier.height(320.dp)
                )
            }
        }
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithTag("pay_pending_notice", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }
}
