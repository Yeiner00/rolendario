package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.theme.MyApplicationTheme
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-mdpi")
class DayDetailVolumeTest {
    @get:Rule val rule = createComposeRule()

    private fun checkComposedCards(count: Int) {
        val date = LocalDate.of(2026, 9, 15)
        val notes = List(count) { DayNote("volume_$it", date.toString(), "Nota $it " + "contenido ".repeat(40)) }
        rule.setContent { MyApplicationTheme {
            DayDetailPanel(date, ShiftConfig.DEFAULT, Modifier.height(320.dp), notes = notes)
        } }
        rule.waitForIdle()
        val composed = rule.onAllNodes(SemanticsMatcher("Note card") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("note_volume_") == true
        }).fetchSemanticsNodes().size
        println("COMPOSED_NOTE_CARDS requested=$count composed=$composed")
        assertTrue("At least the first note is composed", composed > 0)
        assertTrue("Offscreen notes must not all be composed", composed <= minOf(count, 5))
        if (count > 1) {
            rule.onNodeWithTag("day_notes_content").performScrollToNode(hasTestTag("note_volume_${count - 1}"))
            rule.onNodeWithTag("note_volume_${count - 1}").assertIsDisplayed()
        }
    }

    @Test fun oneNoteComposition() = checkComposedCards(1)
    @Test fun twentyNoteComposition() = checkComposedCards(20)
    @Test fun hundredNoteComposition() = checkComposedCards(100)
}
