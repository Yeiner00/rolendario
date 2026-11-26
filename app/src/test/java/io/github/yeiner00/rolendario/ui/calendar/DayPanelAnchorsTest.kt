package io.github.yeiner00.rolendario.ui.calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
class DayPanelAnchorsTest {
    @Test fun `heights map to stops`() { assertEquals(48f, panelHeightForAnchor(DayPanelAnchor.Hidden, availableHeightPx = 1000f), 0.01f); assertEquals(320f, panelHeightForAnchor(DayPanelAnchor.Normal, availableHeightPx = 1000f), 0.01f); assertEquals(700f, panelHeightForAnchor(DayPanelAnchor.Expanded, availableHeightPx = 1000f), 0.01f) }
    @Test fun `expanded always exceeds normal on short screens`() { assertTrue(panelHeightForAnchor(DayPanelAnchor.Expanded, availableHeightPx = 400f) > panelHeightForAnchor(DayPanelAnchor.Normal, availableHeightPx = 400f)) }
    @Test fun `offset dentro de rango se devuelve tal cual`() { assertEquals(200f, heightForOffset(offsetPx = 200f, hiddenPx = 48f, expandedPx = 700f), 0.01f) }
    @Test fun `offset fuera de rango se clampeea`() { assertEquals(48f, heightForOffset(offsetPx = 0f, hiddenPx = 48f, expandedPx = 700f), 0.01f); assertEquals(700f, heightForOffset(offsetPx = 5000f, hiddenPx = 48f, expandedPx = 700f), 0.01f) }
    @Test fun `short budgets retain distinct ordered stops within available space`() {
        for (height in listOf(80f, 100f, 300f, 400f)) {
            val hidden = panelHeightForAnchor(DayPanelAnchor.Hidden, height)
            val normal = panelHeightForAnchor(DayPanelAnchor.Normal, height)
            val expanded = panelHeightForAnchor(DayPanelAnchor.Expanded, height)
            assertTrue(hidden < normal)
            assertTrue(normal < expanded)
            assertTrue(expanded <= height)
        }
    }
}
