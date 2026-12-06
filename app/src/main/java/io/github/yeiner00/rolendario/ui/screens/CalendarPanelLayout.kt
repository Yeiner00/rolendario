package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * La leyenda se mide primero; el panel recibe solo el espacio que puede ocupar.
 *
 * [legendVisibility] (0 a 1) se lee al medir: al apagarse, la leyenda se recorta y
 * transparenta y su espacio pasa al calendario. El panel sigue midiéndose con la
 * leyenda completa, así sus anclas no cambian mientras el dedo lo mueve.
 */
@Composable
internal fun CalendarPanelLayout(
    calendar: @Composable () -> Unit,
    legend: @Composable () -> Unit,
    panel: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    compactWeek: Boolean = false,
    legendVisibility: () -> Float = { 1f }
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
        val visibility = legendVisibility().coerceIn(0f, 1f)
        val shownLegend = (legendPlaceable.height * visibility).roundToInt()
        val shownGap = (gap * visibility).roundToInt()
        val calendarHeight = (height - shownLegend - shownGap - panelPlaceable.height).coerceAtLeast(0)
        val calendarPlaceable = children[0].measure(Constraints.fixed(width, calendarHeight))
        layout(width, height) {
            calendarPlaceable.placeRelative(0, 0)
            when {
                visibility >= 1f -> legendPlaceable.placeRelative(0, calendarHeight)
                visibility > 0f -> legendPlaceable.placeRelativeWithLayer(0, calendarHeight) {
                    alpha = visibility
                    clip = true
                    shape = GenericShape { size, _ -> addRect(Rect(0f, 0f, size.width, shownLegend.toFloat())) }
                }
                // Apagada del todo: no se dibuja.
                else -> Unit
            }
            panelPlaceable.placeRelative(0, calendarHeight + shownLegend + shownGap)
        }
    }
}

/** Fracción del recorrido Normal → Expanded en la que la leyenda termina de apagarse. */
private const val LEGEND_FADE_SPAN = 0.6f

/**
 * Leyenda visible hasta Normal; al seguir subiendo se apaga y en Expanded
 * (modo semana) desaparece. Sin ancla Normal, o sin anclas aún, se queda visible.
 */
internal fun legendVisibilityFor(offset: Float, normalPx: Float, expandedPx: Float): Float {
    if (offset.isNaN() || normalPx.isNaN() || expandedPx.isNaN() || expandedPx <= normalPx) return 1f
    val progress = (offset - normalPx) / (expandedPx - normalPx)
    return (1f - progress / LEGEND_FADE_SPAN).coerceIn(0f, 1f)
}
