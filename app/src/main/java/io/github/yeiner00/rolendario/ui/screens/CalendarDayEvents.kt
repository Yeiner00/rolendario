package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.ui.theme.DayNotePalette

private const val MAX_VISIBLE_EVENTS = 6
private data class CalendarEvent(val label: String, val tag: String, val color: Color)

/** Cambia la colocación en medición; el arrastre no recompone las 42 fechas. */
@Composable
internal fun CalendarDayEvents(
    day: String,
    isToday: Boolean,
    textColor: Color,
    payColor: Color,
    holidayColor: Color,
    hasPay: Boolean,
    hasHoliday: Boolean,
    noteCounts: DayNoteCounts,
    showLabels: () -> Boolean,
    modifier: Modifier = Modifier,
    emphasizeNumber: Boolean = false
) {
    val numberLineHeight = MaterialTheme.typography.bodyMedium.lineHeight
    val total = (if (hasPay) 1 else 0) + (if (hasHoliday) 1 else 0) + noteCounts.notes + noteCounts.reminders
    val events = remember(hasPay, hasHoliday, noteCounts, payColor, holidayColor) {
        buildList {
            if (hasPay) add(CalendarEvent("Pago", "pay_marker", payColor))
            if (hasHoliday) add(CalendarEvent("Feriado", "holiday_marker", holidayColor))
            repeat(minOf(noteCounts.notes, MAX_VISIBLE_EVENTS - size)) {
                add(CalendarEvent("Nota", "note_marker", Color(DayNotePalette.AccentArgb)))
            }
            repeat(minOf(noteCounts.reminders, MAX_VISIBLE_EVENTS - size)) {
                add(CalendarEvent("Recordar", "reminder_marker", Color(DayNotePalette.AccentArgb)))
            }
        }
    }
    Layout(
        modifier = modifier,
        content = {
            Text(day, color = textColor, style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isToday || emphasizeNumber) FontWeight.ExtraBold else FontWeight.SemiBold,
                textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.testTag("day_number"))
            events.forEach { event -> CalendarEventMarker(event) }
            // Opciones acotadas: solo se coloca el contador que cabe en esta altura.
            // El texto y las celdas conservan su identidad al invertir el gesto.
            repeat(minOf(events.size + 1, total)) { count ->
                Text("+${total - count}", color = textColor,
                    fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("event_overflow"))
            }
        }
    ) { children, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val number = children[0].measure(Constraints(
            maxWidth = width, maxHeight = minOf(height, numberLineHeight.roundToPx())))
        val gap = 3.dp.roundToPx()
        val top = number.height + gap
        val available = (height - top).coerceAtLeast(0)
        val labelHeight = 17.sp.roundToPx()
        val dot = 6.dp.roundToPx()
        val labels = showLabels() && height >= 70.dp.roundToPx() && available >= labelHeight
        val overflowStart = 1 + events.size
        var visible = 0
        var overflow: androidx.compose.ui.layout.Placeable? = null
        if (total > 0 && available >= dot) {
            if (labels) {
                val capacity = minOf(MAX_VISIBLE_EVENTS, (available + gap) / (labelHeight + gap))
                visible = if (total <= capacity) total else (capacity - 1).coerceAtLeast(0)
                if (visible < total) {
                    overflow = children[overflowStart + visible].measure(
                        Constraints(maxWidth = width, maxHeight = labelHeight))
                }
            } else {
                visible = minOf(events.size, (width + gap) / (dot + gap))
                if (visible < total) {
                    // Reservar el ancho real de +N incluso con cientos de entradas.
                    while (true) {
                        val candidate = children[overflowStart + visible].measure(
                            Constraints(maxWidth = width, maxHeight = available))
                        if (visible == 0 || visible * (dot + gap) + candidate.width <= width) {
                            overflow = candidate
                            break
                        }
                        visible--
                    }
                }
            }
        }
        val markerHeight = if (labels) labelHeight else dot
        val markers = (0 until visible).map {
            children[1 + it].measure(Constraints.fixed(if (labels) width else dot, markerHeight))
        }
        val rowWidth = visible * dot + (visible - 1).coerceAtLeast(0) * gap +
            (overflow?.let { it.width + if (visible > 0) gap else 0 } ?: 0)
        layout(width, height) {
            number.placeRelative((width - number.width) / 2, 0)
            if (labels) {
                markers.forEachIndexed { index, marker -> marker.placeRelative(0, top + index * (labelHeight + gap)) }
                overflow?.placeRelative((width - overflow.width) / 2, top + visible * (labelHeight + gap))
            } else {
                val start = (width - rowWidth) / 2
                val rowHeight = maxOf(dot, overflow?.height ?: 0)
                markers.forEachIndexed { index, marker ->
                    marker.placeRelative(start + index * (dot + gap), top + (rowHeight - dot) / 2)
                }
                overflow?.placeRelative(start + visible * (dot + gap), top)
            }
        }
    }
}

@Composable
private fun CalendarEventMarker(event: CalendarEvent) {
    Layout(
        modifier = Modifier.testTag(event.tag).drawWithCache {
            val radius = if (size.height <= 6.dp.toPx()) 1.dp.toPx() else 3.dp.toPx()
            onDrawBehind { drawRoundRect(event.color, cornerRadius = CornerRadius(radius)) }
        },
        content = {
            Text(event.label, color = Color(DayNotePalette.OnAccentArgb),
                fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                letterSpacing = 0.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("event_label"))
        }
    ) { children, constraints ->
        val label = if (constraints.maxHeight > 6.dp.roundToPx()) {
            val textWidth = (constraints.maxWidth - 2.dp.roundToPx()).coerceAtLeast(0)
            children[0].measure(Constraints(
                minWidth = textWidth, maxWidth = textWidth,
                maxHeight = constraints.maxHeight))
        } else null
        layout(constraints.maxWidth, constraints.maxHeight) {
            label?.placeRelative((constraints.maxWidth - label.width) / 2, (constraints.maxHeight - label.height) / 2)
        }
    }
}
