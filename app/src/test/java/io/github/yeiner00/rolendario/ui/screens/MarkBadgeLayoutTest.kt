package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Constraints
import io.github.yeiner00.rolendario.data.entity.DayMark
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** La capacidad depende del espacio real, y el catálogo determina el orden. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w360dp-h800dp-mdpi")
class MarkBadgeLayoutTest {
    @get:Rule val rule = createComposeRule()

    private val extra = Mark("extra", "Horas extra", "clock", "HE", "green", null, 2)
    private val catalog = MarkCatalog(listOf(Mark.guard(GuardShift.DAY), Mark.guard(GuardShift.NIGHT), extra))
    private val counts = mutableStateOf(DayNoteCounts())
    private val labels = mutableStateOf(false)
    private val size = mutableStateOf(50 to 44)
    private val marks = mutableStateOf(catalog)

    private fun show() {
        rule.setContent { RolendarioTheme {
            CompositionLocalProvider(LocalMarkCatalog provides marks.value) {
                CalendarDayEvents("15", false, Color.Black, Color.Green, Color.Magenta,
                    false, false, counts.value, { labels.value },
                    modifier = Modifier.layout { measurable, _ ->
                        val (width, height) = size.value
                        val child = measurable.measure(Constraints.fixed(width, height))
                        layout(width, height) { child.place(0, 0) }
                    }, markerStyle = GuardMarkerStyle.ICONS)
            }
        } }
    }

    private fun placed(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().any { it.layoutInfo.isPlaced }
    private fun placedTags() = rule.onAllNodes(SemanticsMatcher("insignia") { node ->
        node.layoutInfo.isPlaced && node.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag)
            ?.let { it.startsWith("mark_marker_") || it.startsWith("badge_overflow_") || it.endsWith("note_marker") || it == "reminder_marker" } == true
    }, useUnmergedTree = true).fetchSemanticsNodes()
        .sortedBy { it.boundsInRoot.left }
        .map { it.config[androidx.compose.ui.semantics.SemanticsProperties.TestTag] }

    @Test fun `a guard and a note show both badges as before`() {
        counts.value = DayNoteCounts(notes = 1, marks = listOf(DayMark("NIGHT")))
        show()
        assertEquals(listOf("mark_marker_NIGHT", "note_marker"), placedTags())
    }

    @Test fun `two marks without a note show both in catalog order`() {
        counts.value = DayNoteCounts(marks = listOf(DayMark("extra"), DayMark("DAY")))
        show()
        assertEquals(listOf("mark_marker_DAY", "mark_marker_extra"), placedTags())
    }

    @Test fun `three or more show the first mark and a gray plus N`() {
        counts.value = DayNoteCounts(reminders = 1, marks = listOf(DayMark("extra"), DayMark("NIGHT"), DayMark("DAY")))
        show()
        assertEquals(listOf("mark_marker_DAY", "badge_overflow_3"), placedTags())
        // El orden lo decide el catálogo, no el registro.
        val reordered = MarkCatalog(listOf(extra, Mark.guard(GuardShift.NIGHT), Mark.guard(GuardShift.DAY)))
        rule.runOnIdle { marks.value = reordered }
        rule.waitForIdle()
        assertEquals(listOf("mark_marker_extra", "badge_overflow_3"), placedTags())
    }

    @Test fun `four badges fill two columns before falling back to a count in a short cell`() {
        counts.value = DayNoteCounts(notes = 2, marks = listOf(DayMark("extra"), DayMark("NIGHT"), DayMark("DAY")))
        size.value = 46 to 100
        show()
        val tags = listOf("mark_marker_DAY", "mark_marker_NIGHT", "mark_marker_extra", "note_marker")
        val (first, second, third, fourth) = tags.map { rule.onNodeWithTag(it).assertIsDisplayed().fetchSemanticsNode().boundsInRoot }
        assertTrue(second.bottom < first.top && fourth.bottom < third.top)
        assertTrue(first.right < third.left)
        assertEquals(first.left, second.left, 0.5f)
        assertEquals(first.bottom, third.bottom, 0.5f)
        assertEquals(23f, (first.left + third.right) / 2, 0.5f)
        assertFalse(placed("badge_overflow_1"))
        rule.runOnIdle { size.value = 46 to 44 }
        rule.waitForIdle()
        assertEquals(listOf("mark_marker_DAY", "badge_overflow_3"), placedTags())
    }

    @Test fun `a deleted mark still gets a neutral badge`() {
        counts.value = DayNoteCounts(marks = listOf(DayMark("borrada")))
        show()
        assertTrue(placed("mark_marker_borrada"))
    }
}
