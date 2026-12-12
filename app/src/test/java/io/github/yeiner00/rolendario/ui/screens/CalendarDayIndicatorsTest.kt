package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.data.entity.copyRole
import android.app.Application
import android.provider.Settings
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
class CalendarDayIndicatorsTest {
    @get:Rule val rule = createComposeRule()
    private val today = LocalDate.of(2026, 1, 13)
    private val initialSelection = LocalDate.of(2026, 1, 3)
    private val selected = mutableStateOf(initialSelection)
    private val taps = mutableListOf<LocalDate>()

    private fun show() {
        rule.setContent {
            RolendarioTheme {
                CalendarDaysGrid(
                    currentMonth = YearMonth.of(2026, 1),
                    selectedDate = selected.value,
                    config = ShiftConfig.DEFAULT.copyRole(referenceDate = "2026-01-01"),
                    isExpanded = false,
                    onDayClick = { taps += it; selected.value = it },
                    today = today,
                    noteCounts = mapOf(today to DayNoteCounts(notes = 1))
                )
            }
        }
        rule.waitForIdle()
    }

    private fun dateMatcher(date: LocalDate) = hasContentDescription(
        "Día ${date.dayOfMonth}, ${date.month.getDisplayName(TextStyle.FULL, appLocale)} de ${date.year},",
        substring = true
    )

    private fun day(date: LocalDate) = rule.onNode(dateMatcher(date))

    private fun marker(tag: String, date: LocalDate) = rule.onNode(
        hasTestTag(tag) and hasAnyAncestor(dateMatcher(date)),
        useUnmergedTree = true
    )

    private fun surface(date: LocalDate) = marker("day_surface", date)

    private fun assertSameBounds(expected: Rect, actual: Rect) {
        assertEquals(expected.left, actual.left, 0.01f)
        assertEquals(expected.top, actual.top, 0.01f)
        assertEquals(expected.width, actual.width, 0.01f)
        assertEquals(expected.height, actual.height, 0.01f)
    }

    @Test fun addingAndRemovingNotesKeepsNumberAndTapTargetInPlace() {
        val counts = mutableStateOf<Map<LocalDate, DayNoteCounts>>(emptyMap())
        rule.setContent {
            RolendarioTheme {
                CalendarDaysGrid(
                    currentMonth = YearMonth.from(initialSelection),
                    selectedDate = initialSelection, config = ShiftConfig.DEFAULT, isExpanded = true,
                    today = today, onDayClick = { taps += it }, noteCounts = counts.value
                )
            }
        }
        val date = initialSelection
        val id = day(date).fetchSemanticsNode().id
        val bounds = day(date).fetchSemanticsNode().boundsInRoot
        val number = marker("day_number", date).fetchSemanticsNode().boundsInRoot
        for (hasNote in listOf(true, false)) {
            rule.runOnIdle { counts.value = if (hasNote) mapOf(date to DayNoteCounts(notes = 1)) else emptyMap() }
            if (hasNote) marker("note_marker", date).assertIsDisplayed() else marker("note_marker", date).assertDoesNotExist()
            assertEquals(id, day(date).fetchSemanticsNode().id)
            assertSameBounds(bounds, day(date).fetchSemanticsNode().boundsInRoot)
            assertSameBounds(number, marker("day_number", date).fetchSemanticsNode().boundsInRoot)
            day(date).assertIsSelected().performClick()
        }
        assertEquals(listOf(date, date), taps)
    }

    // Los nombres de prueba se conservan; las aserciones siguen el diseño restaurado.
    @Test fun `today keeps its circle independently of selection and coexists with note and pay markers`() {
        show()
        day(initialSelection).assertIsSelected()
        day(today).assertIsNotSelected()
            .assert(hasContentDescription(", hoy", substring = true))
        rule.onAllNodesWithTag("today_marker", useUnmergedTree = true).assertCountEquals(1)
        rule.onAllNodesWithTag("selection_marker", useUnmergedTree = true).assertCountEquals(1)
        assertSameBounds(day(today).fetchSemanticsNode().boundsInRoot,
            marker("today_marker", today).fetchSemanticsNode().boundsInRoot)
        assertSameBounds(day(initialSelection).fetchSemanticsNode().boundsInRoot,
            marker("selection_marker", initialSelection).fetchSemanticsNode().boundsInRoot)

        val markerIds = listOf("today_marker", "note_marker", "pay_marker").associateWith { tag ->
            marker(tag, today).assertIsDisplayed().fetchSemanticsNode().id
        }

        day(today).performClick().assertIsSelected()
        day(initialSelection).assertIsNotSelected()
        rule.onAllNodes(isSelected()).assertCountEquals(1)
        // Hoy seleccionado usa un único marco con la prioridad de selección.
        rule.onAllNodesWithTag("today_marker", useUnmergedTree = true).assertCountEquals(1)
        rule.onAllNodesWithTag("selection_marker", useUnmergedTree = true).assertCountEquals(0)
        assertSameBounds(day(today).fetchSemanticsNode().boundsInRoot,
            marker("today_marker", today).fetchSemanticsNode().boundsInRoot)
        for ((tag, id) in markerIds) {
            assertEquals("El marcador $tag debe sobrevivir a seleccionar hoy", id,
                marker(tag, today).assertIsDisplayed().fetchSemanticsNode().id)
        }
        day(today).assert(hasContentDescription(", hoy", substring = true))
    }

    @Test fun `selection scales only the surface and preserves the hit area and neighboring positions`() {
        show()
        val target = LocalDate.of(2026, 1, 10)
        val neighbor = target.plusDays(1)
        val targetBounds = day(target).fetchSemanticsNode().boundsInRoot
        val neighborBounds = day(neighbor).fetchSemanticsNode().boundsInRoot
        val initialBounds = day(initialSelection).fetchSemanticsNode().boundsInRoot
        val unselectedSurface = surface(target).fetchSemanticsNode().boundsInRoot
        assertSameBounds(targetBounds, unselectedSurface)
        assertSameBounds(initialBounds, surface(initialSelection).fetchSemanticsNode().boundsInRoot)

        day(target).performClick().assertIsSelected()
        val selectedSurface = surface(target).fetchSemanticsNode().boundsInRoot
        assertSameBounds(unselectedSurface, selectedSurface)
        assertSameBounds(targetBounds, marker("selection_marker", target).fetchSemanticsNode().boundsInRoot)
        marker("selection_marker", initialSelection).assertDoesNotExist()
        assertSameBounds(targetBounds, day(target).fetchSemanticsNode().boundsInRoot)
        assertSameBounds(neighborBounds, day(neighbor).fetchSemanticsNode().boundsInRoot)
        assertSameBounds(initialBounds, day(initialSelection).fetchSemanticsNode().boundsInRoot)
        assertSameBounds(initialBounds, surface(initialSelection).fetchSemanticsNode().boundsInRoot)

        // El marco exterior conserva el toque completo de la celda.
        // Usar el centro del lado evita las esquinas redondeadas de la celda.
        val previousTaps = taps.size
        day(target).performTouchInput { click(Offset(0.5f, centerY)) }
        rule.runOnIdle {
            assertEquals(previousTaps + 1, taps.size)
            assertEquals(target, taps.last())
            assertEquals(target, selected.value)
        }
        day(target).assertIsSelected()
    }

    @Test fun `reduced motion applies selection scale without waiting for the timed transition`() {
        val resolver = ApplicationProvider.getApplicationContext<Application>().contentResolver
        val setting = Settings.Global.ANIMATOR_DURATION_SCALE
        val previousScale = Settings.Global.getString(resolver, setting)
        try {
            Settings.Global.putFloat(resolver, setting, 0f)
            show()
            val target = LocalDate.of(2026, 1, 10)
            val unselectedSurface = surface(target).fetchSemanticsNode().boundsInRoot
            val neighbor = target.plusDays(1)
            val neighborBounds = day(neighbor).fetchSemanticsNode().boundsInRoot
            rule.mainClock.autoAdvance = false
            day(target).performClick()
            rule.runOnIdle {
                assertEquals(target, selected.value)
                Snapshot.sendApplyNotifications()
            }
            // Publicar la selección requiere frames; no avanzar el tween de 150 ms.
            rule.mainClock.advanceTimeBy(32)
            rule.waitForIdle()
            day(target).assertIsSelected()
            val selectedSurface = surface(target).fetchSemanticsNode().boundsInRoot
            assertSameBounds(unselectedSurface, selectedSurface)
            assertSameBounds(unselectedSurface,
                marker("selection_marker", target).assertIsDisplayed().fetchSemanticsNode().boundsInRoot)
            marker("selection_marker", initialSelection).assertDoesNotExist()
            assertSameBounds(neighborBounds, day(neighbor).fetchSemanticsNode().boundsInRoot)
        } finally {
            rule.mainClock.autoAdvance = true
            Settings.Global.putString(resolver, setting, previousScale)
        }
    }
}
