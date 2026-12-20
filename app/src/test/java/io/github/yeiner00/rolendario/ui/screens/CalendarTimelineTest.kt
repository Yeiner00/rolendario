package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.entity.copyRole
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
class CalendarTimelineTest {
    @get:Rule val rule = createComposeRule()
    private val original = ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-06-04")
    private val shifted = ShiftChange("2026-06-08", ShiftPattern(8, 8, "2026-06-08", ReferenceType.WORK))
    private val config = mutableStateOf(original)
    private val selected = mutableStateOf(LocalDate.of(2026, 6, 7))
    private val highlighted = SemanticsMatcher.expectValue(
        SemanticsProperties.StateDescription, "En el bloque seleccionado"
    )

    private fun show() {
        rule.setContent {
            RolendarioTheme {
                CalendarDaysGrid(
                    currentMonth = YearMonth.of(2026, 6), selectedDate = selected.value,
                    config = config.value, isExpanded = false, onDayClick = { selected.value = it },
                    today = LocalDate.of(2026, 6, 1)
                )
            }
        }
        rule.waitForIdle()
    }

    private fun day(number: Int) = rule.onNode(hasContentDescription(
        "Día $number, junio de 2026,", substring = true
    ))

    private fun assertRole(number: Int, label: String) {
        day(number).assert(hasContentDescription(", $label", substring = true))
    }

    @Test fun `adding only history updates work prefix to rest and selects the extended rest block`() {
        show()
        assertRole(7, "Trabajo")
        assertRole(8, "Trabajo")
        assertRole(12, "Libre")
        rule.onAllNodes(highlighted).assertCountEquals(8)
        day(8).assert(highlighted)

        // Ningún campo del rol original ni la selección cambia: ambas memorias
        // del calendario deben invalidarse únicamente por el historial nuevo.
        rule.runOnIdle { config.value = config.value.copy(changes = listOf(shifted)) }

        assertRole(7, "Libre")
        assertRole(8, "Trabajo")
        assertRole(12, "Trabajo")
        assertRole(16, "Libre")
        day(7).assertIsSelected().assert(highlighted)
        // El bloque empieza el 27 de mayo, pero solo se marca lo que ya se veía: 31 de mayo a 7 de junio.
        rule.onAllNodes(highlighted).assertCountEquals(8)
        for (number in 1..7) day(number).assert(highlighted)
        day(8).assert(!highlighted)

        day(8).performClick().assertIsSelected()
        rule.onAllNodes(highlighted).assertCountEquals(8)
        for (number in 8..15) day(number).assert(highlighted)
        day(7).assert(!highlighted)
        day(16).assert(!highlighted)
    }

    @Test fun `tapping a day whose period leaves the month never moves the weeks`() {
        config.value = original.copy(changes = listOf(shifted))
        selected.value = LocalDate.of(2026, 6, 12)
        show()
        val cells = rule.onAllNodesWithTag("day_surface", useUnmergedTree = true).fetchSemanticsNodes().size
        assertEquals(35, cells)
        val before = (1..30).associateWith { day(it).fetchSemanticsNode().boundsInRoot }

        // Del 27 de mayo al 7 de junio por arriba; por abajo, el que cruza a julio.
        for (number in listOf(3, 30)) {
            day(number).performClick().assertIsSelected()
            rule.onAllNodesWithTag("day_surface", useUnmergedTree = true).assertCountEquals(cells)
            for ((other, bounds) in before) assertEquals("Día $other", bounds, day(other).fetchSemanticsNode().boundsInRoot)
        }
    }

    @Test fun `another change in the same month keeps earlier roles and updates the selected segment`() {
        config.value = original.copy(changes = listOf(shifted))
        selected.value = LocalDate.of(2026, 6, 12)
        show()
        assertRole(7, "Libre")
        assertRole(11, "Trabajo")
        assertRole(12, "Trabajo")
        day(8).assert(highlighted)
        day(15).assert(highlighted)

        val next = ShiftChange("2026-06-12", ShiftPattern(8, 8, "2026-06-12", ReferenceType.FREE))
        rule.runOnIdle { config.value = config.value.copy(changes = config.value.changes + next) }

        assertRole(7, "Libre")
        assertRole(11, "Trabajo")
        assertRole(12, "Libre")
        assertRole(19, "Libre")
        assertRole(20, "Trabajo")
        day(12).assertIsSelected()
        rule.onAllNodes(highlighted).assertCountEquals(8)
        for (number in 12..19) day(number).assert(highlighted)
        day(11).assert(!highlighted)
        day(20).assert(!highlighted)
    }
}
