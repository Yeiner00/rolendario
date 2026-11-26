package io.github.yeiner00.rolendario.ui.calendar
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test
class MonthPagerTest {
    @Test fun `center page maps to anchor`() { val anchor = YearMonth.of(2026, 9); assertEquals(anchor, monthForPage(anchor, CENTER_PAGE)) }
    @Test fun `plus one page is next month`() { val anchor = YearMonth.of(2026, 9); assertEquals(YearMonth.of(2026, 10), monthForPage(anchor, CENTER_PAGE + 1)) }
    @Test fun `minus twelve pages is previous year`() { val anchor = YearMonth.of(2026, 9); assertEquals(YearMonth.of(2025, 9), monthForPage(anchor, CENTER_PAGE - 12)) }
    @Test fun `pages between counts month delta`() { assertEquals(1, pagesBetween(YearMonth.of(2026, 9), YearMonth.of(2026, 10))); assertEquals(-2, pagesBetween(YearMonth.of(2026, 9), YearMonth.of(2026, 7))); assertEquals(0, pagesBetween(YearMonth.of(2026, 9), YearMonth.of(2026, 9))) }
}
