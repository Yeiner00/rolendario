package io.github.yeiner00.rolendario.ui.calendar
import java.time.YearMonth

// Pager finito: 200 años centrados. Evita Int.MAX_VALUE (overflow, preload infinito)
// y reduce creación de páginas durante el swipe.
const val TOTAL_MONTH_PAGES: Int = 2400
const val CENTER_PAGE: Int = TOTAL_MONTH_PAGES / 2
fun monthForPage(anchorMonth: YearMonth, page: Int): YearMonth = anchorMonth.plusMonths((page - CENTER_PAGE).toLong())
fun pagesBetween(from: YearMonth, to: YearMonth): Int = (to.year - from.year) * 12 + (to.monthValue - from.monthValue)
