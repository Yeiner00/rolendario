package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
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

    private fun show(count: Int, anchor: DayPanelAnchor = DayPanelAnchor.Normal, keep: Boolean = false) {
        if (!keep) notes.value = marks(count)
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
    /**
     * Ancho de la figura y el texto, sin el hueco que sobra a su derecha: con [nameOnly], hasta el
     * fin del nombre, que es lo que se ve en columna.
     */
    private fun titleRight(id: String, nameOnly: Boolean = false): Float {
        val node = rule.onAllNodes(hasAnyAncestor(hasTestTag("note_$id")) and hasText("", substring = true), useUnmergedTree = true)
            .onFirst().fetchSemanticsNode()
        if (!nameOnly) return node.size.width + 22f
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        val text = layouts.first().layoutInput.text.text
        val end = text.indexOf('\u2002').takeIf { it > 0 } ?: text.length
        return layouts.first().getBoundingBox(end - 1).right + 22f
    }
    private fun progressTo(progress: Float) {
        rule.runOnIdle {
            val normal = drag.anchors.positionOf(DayPanelAnchor.Normal)
            val expanded = drag.anchors.positionOf(DayPanelAnchor.Expanded)
            drag.dispatchRawDelta(normal + (expanded - normal) * progress - drag.offset)
        }
        rule.waitForIdle()
    }

    @Test fun `at rest a few entries sit in one list, a line each`() {
        show(4)
        val boxes = ids().map(::bounds)
        for (box in boxes) assertEquals(boxes[0].left, box.left, 0f)
        for (i in 1 until boxes.size) assertEquals(boxes[i - 1].bottom, boxes[i].top, 1f)
        for (box in boxes) assertEquals(22f, box.height, 1f)
        rule.onNodeWithTag("day_more_entries").assertDoesNotExist()
    }

    @Test fun `spare lines go in order to the entries with more to say`() {
        notes.value = marks(3).map { it.copy(text = it.text + " con un detalle tan largo que no cabe en una sola línea".repeat(2)) }
        show(3, keep = true)
        // Tres renglones de 22 y sobran 46: alcanza para la segunda línea de las dos primeras, no de la tercera.
        val (a, b, c) = ids().map { bounds(it).height }
        assertTrue("$a $b", a > 32f && b == a && a <= 42f)
        assertEquals(22f, c, 1f)
    }

    @Test fun `a lone long entry takes every spare line`() {
        notes.value = listOf(DayNote("0", date.toString(), "Un apunte tan largo que ocupa muchas líneas, ".repeat(12)))
        show(1, keep = true)
        val box = bounds("0")
        val area = rule.onNodeWithTag("day_notes_content").fetchSemanticsNode().boundsInRoot
        // Cinco líneas de 20 caben en lo que deja el encabezado, sin salirse de la tarjeta.
        assertTrue("$box", box.height > 95f && box.bottom <= area.bottom)
    }

    @Test fun `entries that do not fit a line each go back to two columns`() {
        show(6)
        val (a, b) = ids().map(::bounds)
        assertEquals(a.top, b.top, 0f)
        assertTrue(a.right < b.left)
        for (box in ids().map(::bounds)) assertEquals(24f, box.height, 1f)
    }

    @Test fun `entries follow the finger into a single column without jumping or overlapping`() {
        show(6)
        val ids = ids()
        val column = (rule.onNodeWithTag("day_notes_content").fetchSemanticsNode().size.width - 8f) / 2
        var before = ids.map(::bounds)
        for (step in 1..40) {
            progressTo(step / 40f)
            val now = ids.map(::bounds)
            for (i in ids.indices) {
                // Sin soltar el dedo cada cosa ya se movió, y nunca de golpe.
                assertTrue("$i en $step", kotlin.math.abs(now[i].top - before[i].top) < 40f && kotlin.math.abs(now[i].left - before[i].left) < 40f)
                for (j in 0 until i) {
                    // Las letras de un título (14dp de alto) nunca pisan las de otro. Llega a la derecha
                    // lo que se ve: el nombre en su columna y, ya en la lista, el renglón entero.
                    val a = now[j]; val b = now[i]
                    val reach = if (morphAcross(step / 40f) < .5f) minOf(titleRight(ids[j], nameOnly = true), column) else titleRight(ids[j])
                    val crosses = b.left < a.left + reach
                    assertTrue("$j y $i se enciman en $step: $a $b", !crosses || kotlin.math.abs(b.top - a.top) >= 14f)
                }
            }
            before = now
        }
        rule.runOnIdle { assertEquals(DayPanelAnchor.Normal, drag.settledValue) }
        for (box in before) assertEquals(before[0].left, box.left, 0f)
        for (i in 1 until ids.size) assertEquals(before[i - 1].bottom, before[i].top, 1f)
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

    @Test fun `open entries grow and get room, still one under the other`() {
        show(5, DayPanelAnchor.Expanded)
        val boxes = ids().map(::bounds)
        for (i in 1 until boxes.size) assertEquals(boxes[i - 1].bottom, boxes[i].top, 1f)
        // La línea de 20 crece a casi 23 y gana cinco de aire arriba y abajo: el renglón de 22 llega a 33.
        for (box in boxes) assertEquals(33f, box.height, 1f)
        // Las marcas siguen con su horario al lado, como a media altura, y se leen una vez.
        rule.onAllNodes(hasText("00:00–11:00", substring = true)).assertCountEquals(3)
    }

    @Test fun `entries grow with the finger`() {
        show(5)
        progressTo(0.5f)
        for (box in ids().map(::bounds)) assertEquals(27.5f, box.height, 1f)
    }

    @Test fun `opening shows what the ellipsis cut`() {
        notes.value = listOf(DayNote("0", date.toString(), "Un apunte tan largo que ocupa muchas líneas, ".repeat(12)))
        show(1, keep = true)
        val rest = bounds("0").height
        progressTo(1f)
        assertTrue("$rest", bounds("0").height > rest + 40f)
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
