package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.yeiner00.rolendario.ui.anim.rememberReducedMotion
import java.time.LocalDate

private const val TOTAL_DAY_PAGES = 20_000
private const val CENTER_DAY_PAGE = TOTAL_DAY_PAGES / 2

/** La fecha que muestra una página; las demás se cuentan desde ella. */
private data class DayPage(val page: Int, val date: LocalDate) {
    fun dateOf(other: Int): LocalDate = date.plusDays((other - page).toLong())
}

/**
 * La tarjeta del día, deslizable: a la izquierda el día siguiente, a la derecha el anterior.
 * [content] recibe la fecha de su página, que durante el gesto no es todavía la marcada.
 *
 * Tocar una fecha del calendario no desliza: la página visible pasa a mostrarla en la misma
 * composición, sin esperar al carrusel.
 */
@Composable
internal fun DayDetailPager(
    selectedDate: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (LocalDate) -> Unit
) {
    val state = remember { PagerState(currentPage = CENTER_DAY_PAGE) { TOTAL_DAY_PAGES } }
    var shown by remember { mutableStateOf(DayPage(CENTER_DAY_PAGE, selectedDate)) }
    var received by remember { mutableStateOf(selectedDate) }
    if (received != selectedDate) {
        received = selectedDate
        // Si es la fecha que acaba de elegir el propio gesto, la página ya la muestra.
        if (shown.date != selectedDate) {
            // Con un deslizamiento a medias, la fecha nueva va en la página donde terminará.
            shown = DayPage(Snapshot.withoutReadObservation { state.targetPage }, selectedDate)
        }
    }
    val latestOnDateChange by rememberUpdatedState(onDateChange)
    LaunchedEffect(state) {
        snapshotFlow { state.settledPage }.collect { page ->
            if (page != shown.page) {
                shown = DayPage(page, shown.dateOf(page))
                latestOnDateChange(shown.date)
            }
        }
    }
    val reducedMotion = rememberReducedMotion()
    // El mismo final corto que el carrusel de meses: la fecha se marca al asentarse.
    val snapSpec = remember(reducedMotion) {
        tween<Float>(durationMillis = if (reducedMotion) 0 else 160, easing = LinearOutSlowInEasing)
    }
    HorizontalPager(
        state = state,
        flingBehavior = PagerDefaults.flingBehavior(state = state, snapAnimationSpec = snapSpec),
        beyondViewportPageCount = 0,
        modifier = modifier.testTag("day_pager"),
        key = { page -> page }
    ) { page -> content(shown.dateOf(page)) }
}
