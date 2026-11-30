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
@Config(sdk = [36], qualifiers = "w320dp-h800dp-mdpi")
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
        onAdd: () -> Unit = {},
        onEdit: (DayNote) -> Unit = {}
    ) {
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) {
                RolendarioTheme {
                    DayDetailPanel(
                        selectedDate = date,
                        config = config,
                        modifier = Modifier.height(320.dp),
                        notes = notes,
                        onAddNote = onAdd,
                        onEditNote = onEdit
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `panel omits the repeated date and leads with a centered compact add button`() {
        var additions = 0
        val notes = listOf(DayNote("first", date.toString(), "Revisar motor"))
        showPanel(notes, onAdd = { additions++ })
        val add = rule.onNodeWithTag("add_day_note")
        // La fecha ya está en el encabezado de la pantalla; el panel no la repite.
        rule.onAllNodesWithTag("day_detail_date", useUnmergedTree = true).assertCountEquals(0)
        rule.onAllNodesWithText("Miércoles, 30 de septiembre", useUnmergedTree = true).assertCountEquals(0)
        add.assertIsDisplayed().assertIsEnabled()
            .assertContentDescriptionEquals("Agregar nota o recordatorio")
        val addBounds = add.fetchSemanticsNode().boundsInRoot
        val noteBounds = rule.onNodeWithTag("note_first").fetchSemanticsNode().boundsInRoot
        assertEquals("Agregar mide lo mismo que una tarjeta de una línea", noteBounds.height, addBounds.height, 1f)
        assertTrue("Agregar se ajusta a su texto", addBounds.width < noteBounds.width / 2)
        assertEquals("Agregar queda centrado", noteBounds.center.x, addBounds.center.x, 1f)
        assertTrue("Agregar va antes que los detalles", addBounds.bottom <= noteBounds.top)
        add.performClick()
        rule.runOnIdle { assertEquals(1, additions) }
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
