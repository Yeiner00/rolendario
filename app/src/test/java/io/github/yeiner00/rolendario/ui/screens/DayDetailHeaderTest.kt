package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w320dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DayDetailHeaderTest {
    @get:Rule
    val rule = createComposeRule()

    private val date = LocalDate.of(2026, 9, 30)
    private val config = ShiftConfig(
        workDays = 8,
        freeDays = 8,
        referenceDate = "2026-05-19",
        referenceType = ReferenceType.WORK,
        workLabel = "Trabajo",
        freeLabel = "Libre"
    )

    private fun showPanel(
        notes: List<DayNote> = emptyList(),
        selected: LocalDate = date,
        today: LocalDate = LocalDate.of(2026, 9, 10),
        onAdd: () -> Unit = {},
        onEdit: (DayNote) -> Unit = {}
    ) {
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) {
                RolendarioTheme {
                    DayDetailPanel(
                        selectedDate = selected,
                        config = config,
                        modifier = Modifier.height(320.dp),
                        notes = notes,
                        onAddNote = { onAdd() },
                        onEditNote = onEdit,
                        today = today
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `long date and add action remain complete and separate with enlarged text`() {
        var additions = 0
        showPanel(onAdd = { additions++ })
        val dateNode = rule.onNodeWithTag("day_detail_date", useUnmergedTree = true)
        val add = rule.onNodeWithTag("add_day_note")
        dateNode.assertTextEquals("Miércoles 30 sep")
        rule.onNodeWithTag("day_detail_shift").assertTextContains("Trabajo", substring = true)
            .assertTextContains("de\u00A08", substring = true)
        rule.onNodeWithText("En 20 d", substring = true).assertIsDisplayed()
        // El fondo compacto puede ser menor; los toques conservan su área mínima.
        add.assertIsDisplayed().assertIsEnabled()
            .assertContentDescriptionEquals("Agregar apunte")
            .assertWidthIsEqualTo(44.dp).assertHeightIsEqualTo(44.dp)
            .assertTouchWidthIsEqualTo(48.dp).assertTouchHeightIsEqualTo(48.dp)
        rule.onAllNodesWithText("Agregar", useUnmergedTree = true).assertCountEquals(0)

        val layouts = mutableListOf<TextLayoutResult>()
        dateNode.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { check(it(layouts)) }
        val layout = layouts.single()
        val dateBounds = dateNode.fetchSemanticsNode().boundsInRoot
        val addBounds = add.fetchSemanticsNode().boundsInRoot
        assertTrue("La fecha debe ocupar como máximo dos líneas", layout.lineCount in 1..2)
        assertFalse("La fecha no debe perder líneas", layout.multiParagraph.didExceedMaxLines)
        assertEquals("La fecha debe verse completa", layout.layoutInput.text.length,
            layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        for (line in 0 until layout.lineCount) {
            val text = layout.layoutInput.text.text.substring(layout.getLineStart(line), layout.getLineEnd(line)).trim()
            assertFalse("Separador suelto en $text", text.startsWith("·") || text.endsWith("·"))
            assertFalse("La fecha no debe abreviarse", layout.isLineEllipsized(line))
            assertTrue("Cada línea debe caber en su espacio", layout.getLineRight(line) <= dateBounds.width + 1f)
        }
        assertFalse("La fecha no debe recortarse en altura", layout.didOverflowHeight)
        assertTrue("La fecha no debe invadir Agregar", dateBounds.right <= addBounds.left)
        assertEquals("Fecha y botón deben quedar centrados verticalmente",
            rule.onNodeWithTag("day_detail_header").fetchSemanticsNode().boundsInRoot.center.y, addBounds.center.y, 1f)
        add.performClick()
        // Catálogo vacío: el + abre el apunte directo, sin menú.
        rule.runOnIdle { assertEquals(1, additions) }
    }

    @Test fun nextYearHeaderNeverLeavesASeparatorAlone() {
        showPanel(selected = LocalDate.of(2027, 1, 2), today = LocalDate.of(2026, 12, 12))
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithTag("day_detail_date", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { check(it(layouts)) }
        val result = layouts.single()
        assertTrue(result.layoutInput.text.text.contains("2027"))
        assertTrue(result.lineCount in 1..2)
        for (line in 0 until result.lineCount) {
            val value = result.layoutInput.text.text.substring(result.getLineStart(line), result.getLineEnd(line)).trim()
            assertFalse("Separador suelto en $value", value.startsWith("·") || value.endsWith("·"))
            assertFalse(result.isLineEllipsized(line))
        }
    }

    @Test
    fun `scrolling notes preserves header position and working add and edit actions`() {
        val notes = List(20) { index ->
            DayNote("detail_$index", date.toString(), "Nota de seguimiento número $index", reminderTime = "18:00")
        }
        var additions = 0
        var edited: DayNote? = null
        showPanel(notes, onAdd = { additions++ }, onEdit = { edited = it })
        val header = rule.onNodeWithTag("day_detail_header")
        val add = rule.onNodeWithTag("add_day_note")
        val headerBefore = header.fetchSemanticsNode().boundsInRoot
        val addBefore = add.fetchSemanticsNode().boundsInRoot
        val firstNoteBefore = rule.onNodeWithTag("note_detail_0").fetchSemanticsNode().boundsInRoot

        rule.onNodeWithTag("day_notes_content").performTouchInput { swipeUp() }
        rule.waitForIdle()
        val firstNoteAfter = rule.onAllNodesWithTag("note_detail_0").fetchSemanticsNodes().firstOrNull()?.boundsInRoot
        assertTrue("La lista debe haberse desplazado", firstNoteAfter == null || firstNoteAfter.top < firstNoteBefore.top)
        assertEquals(headerBefore, header.fetchSemanticsNode().boundsInRoot)
        assertEquals(addBefore, add.fetchSemanticsNode().boundsInRoot)
        add.assertIsDisplayed().performClick()
        // Catálogo vacío: el + abre el apunte directo, sin menú.
        rule.runOnIdle { assertEquals(1, additions) }

        // Llevar la última nota a la vista también comprueba que no se pierda
        // el scroll al mantener fija la nueva cabecera.
        rule.onNodeWithTag("day_notes_content").performScrollToNode(hasTestTag("note_detail_19"))
        rule.onNodeWithTag("note_detail_19").assertIsDisplayed().performClick()
        rule.runOnIdle { assertEquals(notes.last(), edited) }
        header.assertIsDisplayed()
        add.assertIsDisplayed()
    }
}
