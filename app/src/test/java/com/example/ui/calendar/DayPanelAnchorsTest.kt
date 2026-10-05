package com.example.ui.calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
class DayPanelAnchorsTest {
    @Test fun `heights map to stops`() { assertEquals(48f, panelHeightForAnchor(DayPanelAnchor.Hidden, availableHeightPx = 1000f), 0.01f); assertEquals(320f, panelHeightForAnchor(DayPanelAnchor.Normal, availableHeightPx = 1000f), 0.01f); assertEquals(700f, panelHeightForAnchor(DayPanelAnchor.Expanded, availableHeightPx = 1000f), 0.01f) }
    @Test fun `snap goes to nearest stop`() { val anchors = mapOf(DayPanelAnchor.Hidden to 48f, DayPanelAnchor.Normal to 320f, DayPanelAnchor.Expanded to 700f); assertEquals(DayPanelAnchor.Hidden, targetAnchor(currentOffsetPx = 100f, velocityPxPerSec = 0f, anchors = anchors)); assertEquals(DayPanelAnchor.Normal, targetAnchor(currentOffsetPx = 300f, velocityPxPerSec = 0f, anchors = anchors)); assertEquals(DayPanelAnchor.Expanded, targetAnchor(currentOffsetPx = 650f, velocityPxPerSec = 0f, anchors = anchors)) }
    @Test fun `strong fling jumps one stop in fling direction`() { val anchors = mapOf(DayPanelAnchor.Hidden to 48f, DayPanelAnchor.Normal to 320f, DayPanelAnchor.Expanded to 700f); assertEquals(DayPanelAnchor.Expanded, targetAnchor(currentOffsetPx = 330f, velocityPxPerSec = -3000f, anchors = anchors)); assertEquals(DayPanelAnchor.Hidden, targetAnchor(currentOffsetPx = 310f, velocityPxPerSec = 3000f, anchors = anchors)) }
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
