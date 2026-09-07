package com.example.ui.calendar
import java.time.YearMonth
const val CENTER_PAGE: Int = Int.MAX_VALUE / 2
fun monthForPage(anchorMonth: YearMonth, page: Int): YearMonth = anchorMonth.plusMonths((page - CENTER_PAGE).toLong())
fun pagesBetween(from: YearMonth, to: YearMonth): Int = (to.year - from.year) * 12 + (to.monthValue - from.monthValue)
