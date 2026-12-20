package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.toDayNoteCounts
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import androidx.compose.runtime.CompositionLocalProvider
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.ui.theme.RolendarioTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "+w393dp-h851dp-mdpi")
class MarkPanelTest {
    @get:Rule val rule = createComposeRule()
    private val today = LocalDate.of(2026, 12, 5)

    private val extra = Mark("extra", "Horas extra", "clock", "HE", "green", null, 2)
    private val catalog = MarkCatalog(listOf(Mark.guard(GuardShift.DAY), Mark.guard(GuardShift.NIGHT), extra))

    private fun show(date: LocalDate, notes: List<DayNote>, marks: MarkCatalog = catalog, height: Int = 420,
                     config: ShiftConfig = ShiftConfig.DEFAULT, onAdd: (DayEntry) -> Unit = {}) {
        rule.setContent {
            RolendarioTheme {
                CompositionLocalProvider(LocalMarkCatalog provides marks) {
                    DayDetailPanel(date, config, Modifier.height(height.dp), notes = notes,
                        onAddNote = onAdd, today = today)
                }
            }
        }
    }

    @Test fun `mark cards come first in catalog order with their hours`() {
        val notes = listOf(
            DayNote("n", today.toString(), "Relevo a las 18:00"),
            DayNote("x", today.toString(), "", markId = "extra", markHours = "15:00–18:00"),
            DayNote("g", today.toString(), "", markId = GuardShift.NIGHT.name, markHours = GuardShift.NIGHT.hours),
            DayNote("gone", today.toString(), "", markId = "borrada", markHours = "08:00–12:00")
        )
        show(today, notes, height = 760)
        // Cada marca con su horario al lado, en el mismo renglón.
        rule.onNodeWithText("Guardia de noche\u200200:00–11:00").assertIsDisplayed()
        rule.onNodeWithText("Horas extra\u200215:00–18:00").assertIsDisplayed()
        // Una marca eliminada del catálogo conserva su registro con nombre neutro.
        rule.onNodeWithText("Marca eliminada", substring = true).assertIsDisplayed()
        fun top(id: String) = rule.onNodeWithTag("note_$id").fetchSemanticsNode().boundsInRoot.top
        assertEquals(listOf("g", "x", "gone", "n"), listOf("g", "x", "gone", "n").sortedBy(::top))
    }

    @Test fun guardWithoutHoursDoesNotDisplayCatalogHours() {
        show(today, listOf(DayNote("g", today.toString(), "", markId = GuardShift.NIGHT.name)))
        rule.onNodeWithText("Guardia de noche").assertIsDisplayed()
        rule.onNodeWithText("00:00–11:00").assertDoesNotExist()
    }

    @Test fun `add menu offers apunte and each mark in catalog order and reports the choice`() {
        var picked: DayEntry? = null
        show(today, emptyList()) { picked = it }
        rule.onNodeWithTag("add_day_note").performClick()
        rule.onNodeWithText("Apunte").assertIsDisplayed()
        val tops = listOf("DAY", "NIGHT", "extra").map {
            rule.onNodeWithTag("add_entry_mark_$it").assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        }
        assertEquals(tops.sorted(), tops)
        rule.onNodeWithTag("add_entry_mark_extra").assert(hasText("Horas extra")).performClick()
        rule.runOnIdle { assertEquals(DayEntry.MarkEntry("extra"), picked) }
    }

    @Test fun `with an empty catalog the plus button opens the note directly`() {
        var picked: DayEntry? = null
        show(today, emptyList(), marks = MarkCatalog()) { picked = it }
        rule.onNodeWithContentDescription("Agregar apunte").performClick()
        rule.onNodeWithTag("add_entry_menu").assertDoesNotExist()
        rule.runOnIdle { assertEquals(DayEntry.Note, picked) }
    }

    @Test fun `add menu opens above the button aligned to its right edge`() {
        val provider = AboveAnchorPositionProvider()
        val window = IntSize(400, 800)
        val menu = IntSize(160, 112)
        // Con espacio abajo igual va arriba.
        assertEquals(IntOffset(373 - 160, 500 - 112),
            provider.calculatePosition(IntRect(325, 500, 373, 530), window, LayoutDirection.Ltr, menu))
        // Sin espacio arriba, abajo; nunca fuera de la ventana.
        assertEquals(IntOffset(0, 70),
            provider.calculatePosition(IntRect(40, 40, 100, 70), window, LayoutDirection.Ltr, menu))
        // En horizontal el ancho de ventana descuenta el recorte de la cámara (2340 - 127)
        // pero el botón no: el menú sigue alineado al botón, no al ancho recortado.
        assertEquals(IntOffset(2283 - 315, 499 - 315),
            provider.calculatePosition(IntRect(2148, 499, 2283, 634), IntSize(2213, 1080),
                LayoutDirection.Ltr, IntSize(315, 315)))
    }

    @Test fun `the menu tells TalkBack what the day already has`() {
        show(today, listOf(DayNote("g", today.toString(), "", markId = GuardShift.NIGHT.name)))
        rule.onNodeWithTag("add_day_note").performClick()
        rule.onNodeWithTag("add_entry_mark_NIGHT")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Ya registrada"))
        rule.onNodeWithTag("add_entry_menu")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Agregar al día"))
    }

    @Test fun `a mark with a reminder keeps its single glyph and no bell`() {
        val plain = DayNote("p", today.toString(), "", markId = GuardShift.DAY.name)
        val reminded = DayNote("r", today.toString(), "", markId = GuardShift.NIGHT.name, reminderTime = "08:00")
        show(today, listOf(plain, reminded))
        val glyphs = rule.onAllNodesWithTag("entry_glyph", useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals(2, glyphs.size)
        assertEquals(glyphs[0].size.width, glyphs[1].size.width)
        // En la celda tampoco suma una insignia aparte; el apunte con aviso sí conserva la suya.
        val note = DayNote("n", today.toString(), "Pagar luz", reminderTime = "08:00")
        val counts = listOf(plain, reminded, note).toDayNoteCounts()
        assertEquals(1, counts.reminders)
        assertEquals(0, counts.notes)
        assertEquals(2, counts.marks.size)
    }

    @Test fun `TalkBack reads each card once and names what the tap does`() {
        val notes = listOf(
            DayNote("g", today.toString(), "", markId = GuardShift.NIGHT.name, markHours = GuardShift.NIGHT.hours),
            DayNote("n", today.toString(), "Relevo a las 18:00")
        )
        show(today, notes)
        val guard = rule.onNodeWithTag("note_g").fetchSemanticsNode().config
        // Solo el texto, nombre y horario de corrido: la luna no repite "Guardia de noche".
        assertEquals(listOf("Guardia de noche\u200200:00–11:00"),
            guard.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text })
        assertEquals(emptyList<String>(),
            guard.getOrNull(SemanticsProperties.ContentDescription).orEmpty())
        assertEquals("Editar marca",
            guard[SemanticsActions.OnClick].label)
        assertEquals("Editar apunte", rule.onNodeWithTag("note_n").fetchSemanticsNode()
            .config[SemanticsActions.OnClick].label)
    }

    @Test fun `the holiday notice is a single TalkBack stop`() {
        // 25 dic: Navidad. Un solo nodo con el ícono y el nombre fusionados.
        show(LocalDate.of(2026, 12, 25), emptyList())
        rule.onNodeWithTag("holiday_card")
            .assert(hasContentDescription("Feriado"))
            .assert(hasText("Navidad", substring = true))
        rule.onAllNodesWithContentDescription("Feriado").assertCountEquals(1)
    }

    @Test fun `the header names the state of a day without hours`() {
        val night = ShiftPattern(listOf(ShiftSegment(4, true, "Noche"), ShiftSegment(4, false)), "2026-12-05")
        show(today, emptyList(), config = ShiftConfig(base = night))
        rule.onNodeWithTag("day_detail_date", useUnmergedTree = true)
            .assertTextEquals("Sábado 5 dic")
        rule.onNodeWithText("Hoy").assertIsDisplayed()
        rule.onNodeWithTag("day_detail_shift").assertTextEquals("Noche")
    }

    @Test fun `the header names the shift and its hours`() {
        val night = ShiftPattern(listOf(ShiftSegment(4, true, "Noche", hours = "19:00–07:00"), ShiftSegment(4, false)), "2026-12-05")
        show(today, emptyList(), config = ShiftConfig(base = night))
        rule.onNodeWithTag("day_detail_shift").assertTextEquals("Noche\u00A0· 19:00–07:00\u00A0(+1)")
    }
}
