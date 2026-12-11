package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.utils.Holidays
import io.github.yeiner00.rolendario.utils.MyPayRule
import io.github.yeiner00.rolendario.utils.PayCalendar
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
class CalendarLegendTest {
    @get:Rule val rule = createComposeRule()
    private val config = mutableStateOf(ShiftConfig.DEFAULT)

    private fun role(vararg names: String) = ShiftConfig.DEFAULT.copy(base = ShiftPattern(
        names.mapIndexed { i, name -> ShiftSegment(2, true, name, i) } + ShiftSegment(2, false), "2026-12-01"))

    private fun show() {
        val holidays = Holidays.forCountry(Holidays.COSTA_RICA)
        rule.setContent {
            RolendarioTheme {
                CompositionLocalProvider(LocalHolidays provides holidays,
                    LocalPays provides PayCalendar(MyPayRule.GOVERNMENT, holidays)) {
                    CalendarColorLegend(config.value, month = YearMonth.of(2026, 12))
                }
            }
        }
        rule.waitForIdle()
    }

    private fun legend() = rule.onNodeWithTag("calendar_legend", useUnmergedTree = true).fetchSemanticsNode()

    private fun labels() = legend().children.flatMap { child ->
        child.children.flatMap { it.config.getOrElse(SemanticsProperties.Text) { emptyList() } }.map { it.text } +
            child.config.getOrElse(SemanticsProperties.Text) { emptyList() }.map { it.text }
    }

    // Robolectric mide el texto a ~1dp por letra: que quepa en una línea se comprueba en el teléfono.
    @Test fun `the legend shows only the role holidays and payments, known without waiting for notes`() {
        show()
        assertEquals(listOf("Trabajo", "Libre", "Feriado", "Pago"), labels())
        rule.runOnIdle { config.value = role("Mañana", "Tarde", "Noche") }
        rule.waitForIdle()
        assertEquals(listOf("Mañana", "Tarde", "Noche", "Libre", "Feriado", "Pago"), labels())
    }
}
