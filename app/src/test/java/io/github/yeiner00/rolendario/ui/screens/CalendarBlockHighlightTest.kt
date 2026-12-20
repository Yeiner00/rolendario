package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.entity.copyRole
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CalendarBlockHighlightTest {
    @get:Rule val rule = createComposeRule()
    private val selected = mutableStateOf(LocalDate.of(2026, 1, 3))
    private val config = mutableStateOf(ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-01-01"))
    private val highlighted = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "En el bloque seleccionado")

    private fun show() {
        rule.setContent { RolendarioTheme {
            CalendarDaysGrid(YearMonth.of(2026, 1), selected.value, config.value,
                false, { selected.value = it }, noteCounts = mapOf(LocalDate.of(2026, 1, 13) to DayNoteCounts(notes = 1)))
        } }
        rule.waitForIdle()
    }

    private fun day(date: LocalDate) = rule.onNode(hasContentDescription(
        "Día ${date.dayOfMonth}, ${date.month.getDisplayName(TextStyle.FULL, appLocale)} de ${date.year},",
        substring = true))

    private fun assertBlock(start: LocalDate, end: LocalDate) {
        rule.onAllNodes(highlighted).assertCountEquals((end.toEpochDay() - start.toEpochDay() + 1).toInt())
        var date = start
        while (date <= end) {
            day(date).assert(highlighted)
            date = date.plusDays(1)
        }
        rule.onAllNodes(isSelected()).assertCountEquals(1)
    }

    @Test fun `tap highlights only the continuous work or rest block and preserves cell identity and markers`() {
        show()
        val january = LocalDate.of(2026, 1, 1)
        val nodeId = day(january.plusDays(2)).fetchSemanticsNode().id
        val markerIds = listOf("note_marker", "pay_marker", "holiday_marker").associateWith { tag ->
            rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().map { it.id }
        }
        assertBlock(january, january.plusDays(7))
        day(january.plusDays(9)).performClick().assertIsSelected()
        assertBlock(january.plusDays(8), january.plusDays(15))
        assertEquals(nodeId, day(january.plusDays(2)).fetchSemanticsNode().id)
        rule.onNodeWithTag("note_marker", useUnmergedTree = true).assertIsDisplayed()
        for ((tag, ids) in markerIds) {
            assertEquals("Los marcadores de $tag deben conservarse", ids,
                rule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().map { it.id })
        }
        day(january.plusDays(19)).performClick().assertIsSelected()
        assertBlock(january.plusDays(16), january.plusDays(23))
        day(january.plusDays(20)).performClick().assertIsSelected()
        assertBlock(january.plusDays(16), january.plusDays(23))
    }

    @Test fun `block includes visible adjacent month dates and updates after configuration changes`() {
        selected.value = LocalDate.of(2026, 1, 31)
        show()
        // El bloque sigue hasta el 1 de febrero, pero no se abre otra semana para mostrarlo.
        assertBlock(LocalDate.of(2026, 1, 25), LocalDate.of(2026, 1, 31))
        day(LocalDate.of(2026, 2, 1)).assertDoesNotExist()
        // De los días vecinos se marca solo lo que el mes ya muestra.
        day(LocalDate.of(2025, 12, 30)).performClick().assertIsSelected()
        assertBlock(LocalDate.of(2025, 12, 28), LocalDate.of(2025, 12, 31))
        rule.runOnIdle {
            selected.value = LocalDate.of(2026, 1, 3)
            config.value = config.value.copyRole(workDays = 2, freeDays = 3)
        }
        assertBlock(LocalDate.of(2026, 1, 3), LocalDate.of(2026, 1, 5))
        rule.runOnIdle { config.value = config.value.copyRole(referenceType = ReferenceType.FREE) }
        assertBlock(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3))
    }

    private fun gridPixels(): IntArray {
        val image = rule.onNodeWithTag("calendar_grid").captureToImage()
        return IntArray(image.width * image.height).also { image.readPixels(it) }
    }

    @Test fun `period outline is complete on the first selection frame and has no fade or tap sheen`() {
        show()
        day(LocalDate.of(2026, 1, 3)).assertIsSelected()
        rule.mainClock.autoAdvance = false
        day(LocalDate.of(2026, 1, 10)).performClick()
        rule.runOnIdle {
            assertEquals(LocalDate.of(2026, 1, 10), selected.value)
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        day(LocalDate.of(2026, 1, 10)).assertIsSelected()
        assertBlock(LocalDate.of(2026, 1, 9), LocalDate.of(2026, 1, 16))
        val firstFrame = gridPixels()
        val recomposer = Recomposer.runningRecomposers.value.single()
        val changes = recomposer.changeCount
        rule.mainClock.advanceTimeBy(240)
        rule.waitForIdle()
        assertArrayEquals("El borde debe dibujarse completo desde el primer frame", firstFrame, gridPixels())
        assertEquals("No hay animación de selección que recomponer", changes, recomposer.changeCount)
        day(LocalDate.of(2026, 1, 10)).performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(80)
        rule.waitForIdle()
        assertArrayEquals("Mantener el dedo no debe añadir un brillo", firstFrame, gridPixels())
        day(LocalDate.of(2026, 1, 10)).performTouchInput { up() }
        assertBlock(LocalDate.of(2026, 1, 9), LocalDate.of(2026, 1, 16))
    }
}
