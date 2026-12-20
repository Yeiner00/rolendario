package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.entity.copyRole
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

/** El círculo sigue al dedo apenas toca la fecha; la selección se confirma al soltar. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DayPressPreviewTest {
    @get:Rule val rule = createComposeRule()

    private val initial = LocalDate.of(2026, 9, 10)
    private val target = LocalDate.of(2026, 9, 16)
    private val selected = mutableStateOf(initial)

    private fun day(date: LocalDate) = hasContentDescription(
        "Día ${date.dayOfMonth}, ${date.month.getDisplayName(java.time.format.TextStyle.FULL, appLocale)} de ${date.year},",
        substring = true)

    private fun numberColor(date: LocalDate): Color {
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNode(hasTestTag("day_number") and hasAnyAncestor(day(date)), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { check(it(layouts)) }
        return layouts.single().layoutInput.style.color
    }

    private fun setContent() = rule.setContent { RolendarioTheme(ThemeMode.OLED_BLACK) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            CalendarDaysGrid(YearMonth.of(2026, 9), selected.value,
                ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-09-01"), false,
                { selected.value = it }, today = LocalDate.of(2026, 9, 20))
        }
    } }

    @Test fun `pressing a day shows it selected before release and commits on up`() {
        setContent()
        val selectedNumber = numberColor(initial)
        val plainNumber = numberColor(target)
        assertNotEquals(selectedNumber, plainNumber)

        rule.onNode(day(target)).performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(200)
        rule.waitForIdle()
        // Aún sin confirmar, pero el número ya va sobre el círculo y el anterior lo soltó.
        assertEquals(initial, selected.value)
        assertEquals(selectedNumber, numberColor(target))
        assertNotEquals(selectedNumber, numberColor(initial))

        rule.onNode(day(target)).performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(target, selected.value)
        assertEquals(selectedNumber, numberColor(target))
        rule.onNode(day(target)).assertIsSelected()
    }

    @Test fun `a swipe that starts right away never moves the selection`() {
        setContent()
        val selectedNumber = numberColor(initial)
        rule.onNode(day(target)).performTouchInput { down(center) }
        rule.waitForIdle()
        // Recién apoyado: la selección anterior sigue en su lugar.
        assertEquals(selectedNumber, numberColor(initial))
        assertNotEquals(selectedNumber, numberColor(target))

        rule.onNode(day(target)).performTouchInput { moveBy(androidx.compose.ui.geometry.Offset(viewConfiguration.touchSlop * 3, 0f)) }
        rule.mainClock.advanceTimeBy(200)
        rule.waitForIdle()
        assertEquals(selectedNumber, numberColor(initial))
        assertNotEquals(selectedNumber, numberColor(target))
        rule.onNode(day(target)).performTouchInput { cancel() }
    }

    @Test fun `a gesture that is cancelled restores the previous selection`() {
        setContent()
        val selectedNumber = numberColor(initial)
        rule.onNode(day(target)).performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(48)
        rule.waitForIdle()
        assertEquals(selectedNumber, numberColor(target))
        assertEquals(initial, selected.value)
        rule.onNode(day(target)).performTouchInput { cancel() }
        rule.waitForIdle()
        assertEquals(initial, selected.value)
        assertEquals(selectedNumber, numberColor(initial))
        assertNotEquals(selectedNumber, numberColor(target))
    }

    @Test fun `early movement suppresses preview without cancelling a valid click`() {
        setContent()
        val selectedNumber = numberColor(initial)
        rule.onNode(day(target)).performTouchInput {
            down(center)
            moveBy(androidx.compose.ui.geometry.Offset(viewConfiguration.touchSlop * 0.75f, 0f))
        }
        rule.mainClock.advanceTimeBy(100)
        rule.waitForIdle()
        assertEquals(selectedNumber, numberColor(initial))
        assertNotEquals(selectedNumber, numberColor(target))
        rule.onNode(day(target)).performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(target, selected.value)
    }
}
