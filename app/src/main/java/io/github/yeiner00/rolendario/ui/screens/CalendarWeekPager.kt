package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.ui.anim.rememberReducedMotion
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

private const val TOTAL_WEEK_PAGES = 10_000
private const val CENTER_WEEK_PAGE = TOTAL_WEEK_PAGES / 2

/** Domingo de la semana de [date]: el calendario empieza en domingo. */
internal fun weekStartOf(date: LocalDate): LocalDate = date.minusDays((date.dayOfWeek.value % 7).toLong())

/** El mismo día de la semana que [date], [weeks] semanas después (o antes si es negativo). */
internal fun sameWeekdayIn(date: LocalDate, weeks: Long): LocalDate = date.plusWeeks(weeks)

/**
 * Modo semana: con el panel al máximo, deslizar pasa de semana en semana. El
 * día marcado se mueve al mismo día de la semana y el mes del encabezado lo
 * sigue cuando la semana cruza de mes.
 */
@Composable
internal fun CalendarWeekPager(
    selectedDate: LocalDate,
    config: ShiftConfig,
    today: LocalDate,
    noteCounts: Map<LocalDate, DayNoteCounts>,
    showPayDates: Boolean,
    onDayClick: (LocalDate) -> Unit,
    onWeekChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    // La página central es la semana marcada al entrar en el modo semana.
    val anchorWeek = remember { weekStartOf(selectedDate) }
    val state = rememberPagerState(initialPage = CENTER_WEEK_PAGE, pageCount = { TOTAL_WEEK_PAGES })
    val reducedMotion = rememberReducedMotion()
    val latestSelected by rememberUpdatedState(selectedDate)
    fun pageOf(date: LocalDate) =
        (CENTER_WEEK_PAGE + ChronoUnit.WEEKS.between(anchorWeek, weekStartOf(date)).toInt()).coerceIn(0, TOTAL_WEEK_PAGES - 1)

    // Deslizar: al asentarse una semana nueva, marcar el mismo día de la semana.
    LaunchedEffect(state) {
        snapshotFlow { state.settledPage }.collect { page ->
            val current = latestSelected
            val weeks = (page - pageOf(current)).toLong()
            if (weeks != 0L) onWeekChange(sameWeekdayIn(current, weeks))
        }
    }
    // Cambios externos (HOY, un aviso): llevar el carrusel a la semana marcada.
    LaunchedEffect(selectedDate) {
        val target = pageOf(selectedDate)
        if (state.isScrollInProgress || state.settledPage == target) return@LaunchedEffect
        try {
            if (!reducedMotion && kotlin.math.abs(target - state.settledPage) == 1) {
                state.animateScrollToPage(target, animationSpec = tween(300))
            } else state.scrollToPage(target)
        } catch (cancelled: CancellationException) {
            // El dedo puede interrumpir el desplazamiento programado.
            currentCoroutineContext().ensureActive()
        }
    }

    HorizontalPager(
        state = state,
        beyondViewportPageCount = 0,
        modifier = modifier.testTag("week_pager"),
        key = { page -> page }
    ) { page ->
        val weekStart = remember(page) { anchorWeek.plusWeeks((page - CENTER_WEEK_PAGE).toLong()) }
        // Cada semana se pinta respecto del mes que tendría el día marcado en ella.
        val month = YearMonth.from(weekStart.plusDays((selectedDate.dayOfWeek.value % 7).toLong()))
        CalendarWeekGrid(
            weekStart = weekStart,
            currentMonth = month,
            selectedDate = selectedDate,
            config = config,
            onDayClick = onDayClick,
            today = today,
            noteCounts = noteCounts,
            showPayDates = showPayDates,
            modifier = Modifier.fillMaxSize()
        )
    }
}
