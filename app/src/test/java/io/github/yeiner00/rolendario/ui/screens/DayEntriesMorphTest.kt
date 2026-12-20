package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import io.github.yeiner00.rolendario.ui.viewmodel.NoteListState
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w393dp-h851dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DayEntriesMorphTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var drag: AnchoredDraggableState<DayPanelAnchor>
    private val date = LocalDate.of(2026, 9, 16)
    private val edited = mutableListOf<String>()
    private val notes = mutableStateOf(emptyList<DayNote>())

    private fun marks(count: Int) = List(count) {
        // Alternar con y sin detalle: las alturas de la lista no son todas iguales.
        if (it % 2 == 0) DayNote("$it", date.toString(), "", markId = GuardShift.NIGHT.name, markHours = "00:00–11:00")
        else DayNote("$it", date.toString(), "Apunte número $it")
    }

    private fun show(count: Int, anchor: DayPanelAnchor = DayPanelAnchor.Normal) {
        notes.value = marks(count)
        rule.setContent {
            RolendarioTheme {
                CompositionLocalProvider(LocalMarkCatalog provides MarkCatalog(listOf(Mark.guard(GuardShift.NIGHT)))) {
                    drag = remember { AnchoredDraggableState(anchor) }
                    DayPanelSection(760.dp, drag, rememberCoroutineScope(), date, ShiftConfig.DEFAULT,
                        isPanelExpanded = drag.settledValue == DayPanelAnchor.Expanded,
                        notesOn = { NoteListState(it, notes.value, loading = false) }, onEditNote = { edited += it.id })
                }
            }
        }
        rule.waitForIdle()
    }

    private fun ids() = dayEntryOrder(notes.value, MarkCatalog(listOf(Mark.guard(GuardShift.NIGHT)))).map { it.id }
    private fun bounds(id: String): Rect = rule.onNodeWithTag("note_$id").fetchSemanticsNode().let { node ->
        Rect(node.positionInRoot, androidx.compose.ui.geometry.Size(node.size.width.toFloat(), node.size.height.toFloat()))
    }
    /** Ancho de la figura y el título, sin el hueco que sobra a su derecha. */
    private fun titleRight(id: String): Float =
        rule.onAllNodes(hasAnyAncestor(hasTestTag("note_$id")) and hasText("", substring = true), useUnmergedTree = true)
            .onFirst().fetchSemanticsNode().size.width + 22f
    private fun progressTo(progress: Float) {
        rule.runOnIdle {
            val normal = drag.anchors.positionOf(DayPanelAnchor.Normal)
            val expanded = drag.anchors.positionOf(DayPanelAnchor.Expanded)
            drag.dispatchRawDelta(normal + (expanded - normal) * progress - drag.offset)
        }
        rule.waitForIdle()
    }

    @Test fun `at rest entries sit in two columns of one line`() {
        show(4)
        val (a, b, c, d) = ids().map(::bounds)
        assertEquals(a.top, b.top, 0f)
        assertEquals(c.top, d.top, 0f)
        assertTrue(a.right < b.left && a.bottom <= c.top)
        assertEquals(a.left, c.left, 0f)
        assertEquals(b.left, d.left, 0f)
        for (box in listOf(a, b, c, d)) assertEquals(24f, box.height, 1f)
        rule.onNodeWithTag("day_more_entries").assertDoesNotExist()
    }

    @Test fun `entries follow the finger into a single column without jumping or overlapping`() {
        show(6)
        val ids = ids()
        var before = ids.map(::bounds)
        for (step in 1..40) {
            progressTo(step / 40f)
            val now = ids.map(::bounds)
            for (i in ids.indices) {
                // Sin soltar el dedo cada cosa ya se movió, y nunca de golpe.
                assertTrue("$i en $step", kotlin.math.abs(now[i].top - before[i].top) < 40f && kotlin.math.abs(now[i].left - before[i].left) < 40f)
                for (j in 0 until i) {
                    // Las letras de un título (14dp de alto) nunca pisan las de otro.
                    val a = now[j]; val b = now[i]
                    val crosses = b.left < a.left + titleRight(ids[j])
                    assertTrue("$j y $i se enciman en $step: $a $b", !crosses || kotlin.math.abs(b.top - a.top) >= 14f)
                }
            }
            before = now
        }
        rule.runOnIdle { assertEquals(DayPanelAnchor.Normal, drag.settledValue) }
        for (box in before) assertEquals(before[0].left, box.left, 0f)
        for (i in 1 until ids.size) assertEquals(before[i - 1].bottom + 4f, before[i].top, 1f)
        // Al bajar, el mismo camino de vuelta.
        progressTo(0f)
        val back = ids.map(::bounds)
        assertEquals(back[0].top, back[1].top, 0f)
        assertTrue(back[0].right < back[1].left)
    }

    @Test fun `entries always advance with the finger instead of sticking on screen`() {
        show(8)
        val ids = ids()
        fun panel() = rule.onNodeWithTag("day_detail_panel").fetchSemanticsNode().size.height.toFloat()
        var height = panel()
        var tops = ids.map { bounds(it).top }
        for (step in 1..20) {
            progressTo(step / 20f)
            val finger = panel() - height
            val now = ids.map { bounds(it).top }
            // En pantalla el panel sube lo que el dedo; lo que la marca baja dentro de él la frena.
            if (step > 1) for (i in ids.indices) assertTrue("${ids[i]} se pega en $step", finger - (now[i] - tops[i]) >= finger * .25f)
            height += finger
            tops = now
        }
    }

    @Test fun `dragging moves entries without recomposing`() {
        show(8)
        progressTo(.1f)
        val recomposer = Recomposer.runningRecomposers.value.single()
        val before = recomposer.changeCount
        val top = bounds(ids()[2]).top
        for (step in 2..8) progressTo(step / 10f)
        assertTrue(bounds(ids()[2]).top > top)
        assertEquals("El arrastre solo debe medir y colocar", before, recomposer.changeCount)
    }

    @Test fun `open entries stack like the plain list and show their details`() {
        show(5, DayPanelAnchor.Expanded)
        val header = rule.onNodeWithTag("day_notes_content").fetchSemanticsNode().boundsInRoot.top
        val morph = ids().map { id -> bounds(id).let { it.top - header to it.height } }
        rule.onAllNodesWithText("00:00–11:00", useUnmergedTree = true).assertCountEquals(3)
        for ((i, entry) in morph.withIndex()) if (i > 0)
            assertEquals(morph[i - 1].first + morph[i - 1].second + 4f, entry.first, 1f)
        assertTrue(morph.first().second > morph.last().second)
    }

    @Test fun `entries beyond six come out of the counter`() {
        show(8)
        rule.onNodeWithTag("day_more_entries").assertIsDisplayed().assertTextEquals("+3 más")
        for (id in ids().drop(5)) rule.onNodeWithTag("note_$id").assertIsNotDisplayed()
        for (step in 1..5) {
            progressTo(step / 20f)
            val counter = rule.onNodeWithTag("day_more_entries").fetchSemanticsNode().boundsInRoot
            assertTrue("El contador se encima en $step", counter.top - bounds(ids()[3]).top >= 20f)
        }
        progressTo(1f)
        rule.onNodeWithTag("day_more_entries").assertIsNotDisplayed()
        for (id in ids()) assertTrue(bounds(id).height > 0f)
        rule.onNodeWithTag("note_${ids()[5]}").assertIsDisplayed()
    }

    @Test fun `each entry opens its own editor in both layouts`() {
        show(4)
        for (id in ids()) rule.onNodeWithTag("note_$id").performClick()
        progressTo(1f)
        for (id in ids()) rule.onNodeWithTag("note_$id").performClick()
        rule.runOnIdle { assertEquals(ids() + ids(), edited) }
    }

    @Test fun `editing a text updates the open list`() {
        show(3, DayPanelAnchor.Expanded)
        val id = "1"
        val before = bounds(id).height
        rule.runOnIdle { notes.value = notes.value.map { if (it.id == id) it.copy(text = "Texto largo ".repeat(80)) else it } }
        rule.waitForIdle()
        assertTrue(bounds(id).height > before + 15f)
    }
}
