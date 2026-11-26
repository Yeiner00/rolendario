package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/** La leyenda se mide primero; el panel recibe solo el espacio que puede ocupar. */
@Composable
internal fun CalendarPanelLayout(
    calendar: @Composable () -> Unit,
    legend: @Composable () -> Unit,
    panel: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    compactWeek: Boolean = false
) {
    // Reservar también la cabecera cuando el usuario aumenta el texto.
    val compactCalendarHeight = 64.dp + 32.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    Layout(content = { calendar(); legend(); panel() }, modifier = modifier) { children, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val legendPlaceable = children[1].measure(Constraints.fixedWidth(width).copy(maxHeight = height))
        val afterLegend = (height - legendPlaceable.height).coerceAtLeast(0)
        val gap = minOf(4.dp.roundToPx(), afterLegend)
        val available = afterLegend - gap
        // En teléfono, Expanded reserva cabecera + una semana legible.
        // En multiventana extrema se sigue compartiendo la altura disponible.
        val reservedCalendarHeight = minOf((if (compactWeek) compactCalendarHeight else 144.dp).roundToPx(), available / 2)
        val panelPlaceable = children[2].measure(
            Constraints.fixedWidth(width).copy(maxHeight = available - reservedCalendarHeight)
        )
        val calendarHeight = available - panelPlaceable.height
        val calendarPlaceable = children[0].measure(Constraints.fixed(width, calendarHeight))
        layout(width, height) {
            calendarPlaceable.placeRelative(0, 0)
            legendPlaceable.placeRelative(0, calendarHeight)
            panelPlaceable.placeRelative(0, calendarHeight + legendPlaceable.height + gap)
        }
    }
}
