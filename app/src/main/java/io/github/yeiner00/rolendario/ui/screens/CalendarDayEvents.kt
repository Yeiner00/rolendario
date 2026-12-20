package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.yeiner00.rolendario.R
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import io.github.yeiner00.rolendario.ui.theme.Inter
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.yeiner00.rolendario.ui.theme.CalendarEventLabelStyle
import io.github.yeiner00.rolendario.ui.theme.ShiftPalette

private const val MAX_VISIBLE_EVENTS = 6
private val MarkerTopGap = 7.dp
private data class CalendarEvent(
    val label: String, val tag: String, val color: Color, val onColor: Color,
    val outline: Color = Color.Unspecified, val guard: GuardShift? = null
)
/** Las etiquetas de los eventos de una celda, leídas una vez por idioma. */
private class EventLabels(resources: android.content.res.Resources) {
    val guard: String = resources.getString(R.string.event_guard)
    val guardDay: String = resources.getString(R.string.event_guard_day_short)
    val guardNight: String = resources.getString(R.string.event_guard_night_short)
    val pay: String = resources.getString(R.string.event_pay)
    val holiday: String = resources.getString(R.string.event_holiday)
    val note: String = resources.getString(R.string.event_note)
    val reminder: String = resources.getString(R.string.event_reminder)
}

private val DefaultNoteColor = Color(0xFF9F72E5)
private val DefaultOnNoteColor = Color(0xFF1A1A1A)

@Composable
internal fun CalendarDayNumber(day: String, color: ColorProducer, bold: Boolean, modifier: Modifier = Modifier) {
    BasicText(day, color = color,
        style = MaterialTheme.typography.bodyMedium.merge(
            fontFamily = Inter, fontSize = 16.sp, letterSpacing = (-0.4).sp,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.SemiBold,
            textAlign = TextAlign.Center),
        maxLines = 1, modifier = modifier.testTag("day_number"))
}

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
    emphasizeNumber: Boolean = false,
    outlineColor: Color = Color.Unspecified,
    cellColor: Color = Color.Unspecified,
    noteColor: Color = DefaultNoteColor,
    onNoteColor: Color = DefaultOnNoteColor,
    guardDayColor: Color = Color(0xFFFF8A3D),
    guardNightColor: Color = Color(0xFF2563C9),
    numberColor: Color = textColor,
    /** Color del número leído al dibujar: la selección cambia sin recomponer. */
    numberColorProducer: ColorProducer? = null,
    markerStyle: GuardMarkerStyle = GUARD_MARKER_STYLE,
    /** Distancia del borde superior de la celda a este contenido: los puntos de esquina la descuentan. */
    contentTop: Dp = 0.dp,
    /** Letra del estado (D, N, "24 h"), abajo a la derecha, cuando el rol tiene varios estados de trabajo. */
    stateLetter: String? = null
) {
    val numberLineHeight = MaterialTheme.typography.bodyMedium.lineHeight
    // Insignias abajo a la izquierda: las marcas en el orden del catálogo y el apunte (lápiz,
    // o campana si alguno tiene recordar). Pago y feriado siguen siendo puntos de color.
    val iconStyle = markerStyle == GuardMarkerStyle.ICONS
    val catalog = LocalMarkCatalog.current
    val corner = remember(iconStyle, noteCounts, catalog) {
        if (!iconStyle) emptyList() else buildList {
            catalog.sorted(noteCounts.marks) { it.id }.forEach { add(CornerBadge(markId = it.id, mark = catalog[it.id])) }
            if (noteCounts.notes + noteCounts.reminders > 0) add(CornerBadge(reminder = noteCounts.reminders > 0))
        }
    }
    // Si no caben todas, las primeras y un "+N" con las demás: uno por cada cantidad posible.
    val cornerOverflow = minOf(corner.size, MAX_DAY_BADGES)
    val total = (if (hasPay) 1 else 0) + (if (hasHoliday) 1 else 0) +
        if (iconStyle) 0 else noteCounts.notes + noteCounts.reminders + if (noteCounts.guard == null) 0 else 1
    val resources = LocalResources.current
    val labels = remember(resources) { EventLabels(resources) }
    val events = remember(iconStyle, hasPay, hasHoliday, noteCounts, payColor, holidayColor, outlineColor, cellColor, noteColor, onNoteColor,
        guardDayColor, guardNightColor, labels) {
        // Solo los puntos que no contrastan 3:1 con la celda reciben aro.
        fun event(label: String, tag: String, color: Color, onColor: Color = Color(0xFF1A1A1A), guard: GuardShift? = null) =
            CalendarEvent(label, tag, color, onColor,
                if (outlineColor.isSpecified && cellColor.isSpecified &&
                    ShiftPalette.contrastRatio(color.toArgb(), cellColor.toArgb()) < 3.0) outlineColor else Color.Unspecified,
                guard)
        buildList {
            // La guardia va primero: nunca queda escondida en el +N.
            if (!iconStyle) noteCounts.guard?.let { shift ->
                val color = if (shift == GuardShift.DAY) guardDayColor else guardNightColor
                val label = if (markerStyle == GuardMarkerStyle.CHIP) labels.guard
                    else if (shift == GuardShift.DAY) labels.guardDay else labels.guardNight
                add(event(label, "guard_marker", color, onGuardColor(color), shift))
            }
            if (hasPay) add(event(labels.pay, "pay_marker", payColor))
            if (hasHoliday) add(event(labels.holiday, "holiday_marker", holidayColor))
            if (!iconStyle) {
                repeat(minOf(noteCounts.notes, MAX_VISIBLE_EVENTS - size)) {
                    add(event(labels.note, "note_marker", noteColor, onNoteColor))
                }
                repeat(minOf(noteCounts.reminders, MAX_VISIBLE_EVENTS - size)) {
                    add(event(labels.reminder, "reminder_marker", noteColor, onNoteColor))
                }
            }
        }
    }
    Layout(
        modifier = modifier,
        content = {
            CalendarDayNumber(day, numberColorProducer ?: ColorProducer { numberColor }, isToday || emphasizeNumber)
            events.forEach { event -> CalendarEventMarker(event, markerStyle) }
            // Opciones acotadas: solo se coloca el contador que cabe en esta altura.
            // El texto y las celdas conservan su identidad al invertir el gesto.
            repeat(minOf(events.size + 1, total)) { count ->
                Text("+${total - count}", color = textColor,
                    style = CalendarEventLabelStyle, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("event_overflow"))
            }
            // Al final: los índices de puntos y contadores no cambian.
            if (corner.isNotEmpty()) {
                val measurer = rememberTextMeasurer()
                corner.forEach { CornerBadgeIcon(it, measurer) }
                for (shown in 0 until cornerOverflow) OverflowBadgeIcon(corner.size - shown, measurer)
            }
            if (stateLetter != null) {
                BasicText(stateLetter, color = { textColor },
                    style = StateLetterStyle, maxLines = 1, modifier = Modifier.testTag("state_letter"))
            }
        }
    ) { children, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val number = children[0].measure(Constraints(
            maxWidth = width, maxHeight = minOf(height, numberLineHeight.roundToPx())))
        val gap = 4.dp.roundToPx()
        val labelHeight = 17.sp.roundToPx()
        val dot = 6.dp.roundToPx()
        // El círculo de hoy/selección se calcula con la línea completa del número
        // (no con el texto medido, que puede ser más bajo) y sobresale 3dp bajo ella.
        // Si la celda lo permite, puntos y etiquetas empiezan 4dp después del
        // círculo; en celdas pequeñas se conserva la separación mínima de antes.
        val circleBase = maxOf(number.height, minOf(numberLineHeight.roundToPx(), height))
        fun clearTop(markerHeight: Int) = (circleBase + MarkerTopGap.roundToPx())
            .coerceAtMost(height - markerHeight).coerceAtLeast(number.height + gap)
        val tallCell = height >= 70.dp.roundToPx() && height - clearTop(labelHeight) >= labelHeight && showLabels()
        val inset = 5.dp.roundToPx()
        val bottomMargin = 3.dp.roundToPx()
        val letter = if (stateLetter == null) null else children.last().measure(
            Constraints(maxWidth = (width - 2 * inset).coerceAtLeast(0), maxHeight = height))
        val letterTop = height - bottomMargin - (letter?.height ?: 0)
        if (iconStyle) {
            // En la celda real el relleno superior ya se descontó del alto disponible.
            val origin = inset - contentTop.roundToPx()
            val stack = 2.dp.roundToPx()
            val dotRight = width - inset
            val numberCenter = dayNumberCenter(width, total > 0, inset, dot)
            val circle = minOf(circleBase / 2 + 4.dp.roundToPx(), numberCenter - 3.dp.roundToPx())
            val side = numberCenter + circle + 1.dp.roundToPx() <= dotRight - dot
            val dotsY = if (side) origin else circleBase + 4.dp.roundToPx()
            val dotBottom = if (total == 0) 0 else if (side) dotsY + total * dot + (total - 1) * stack else dotsY + dot
            val top = maxOf(circleBase + 5.dp.roundToPx(), dotBottom + stack)
            fun badgesBeside(letterWidth: Int, letterHeight: Int) =
                fitDayBadges(corner.size, width, top, height - bottomMargin, inset, letterWidth, letterHeight)
            val fitted = if (corner.isEmpty()) null else badgesBeside(letter?.width ?: 0, letter?.height ?: 0)
            // Celda mínima con una letra larga ("24 h"): manda la marca; el color ya dice el estado.
            val showLetter = fitted == null || fitted.count > 0
            val badges = if (showLetter) fitted else badgesBeside(0, 0)
            val dots = events.indices.map { children[1 + it].measure(Constraints.fixed(dot, dot)) }
            val cornerStart = 1 + events.size + minOf(events.size + 1, total)
            val icons = if (badges == null) emptyList() else List(badges.count) { i ->
                val overflow = corner.size > badges.count && i == badges.count - 1
                val child = cornerStart + i + if (overflow) corner.size else 0
                children[child].measure(Constraints.fixed(badges.size, badges.size))
            }
            return@Layout layout(width, height) {
                number.placeRelative((numberCenter - number.width / 2).coerceIn(0, width - number.width), 0)
                if (showLetter) letter?.placeRelative(width - inset - letter.width, letterTop)
                dots.forEachIndexed { i, marker ->
                    val x = dotRight - dot - if (side) 0 else i * (dot + stack)
                    marker.placeRelative(x, dotsY + if (side) i * (dot + stack) else 0)
                }
                if (badges != null) icons.forEachIndexed { i, badge ->
                    badge.placeRelative(badges.x(i), badges.y(i))
                }
            }
        }
        val labels = tallCell
        // Chip de guardia: fila propia sobre los puntos. Si no cabe junto con ellos,
        // la guardia vuelve a ser un triángulo del tamaño de un punto.
        val chipHeight = GuardChipHeight.roundToPx()
        val chipGap = 3.dp.roundToPx()
        val hasGuard = events.firstOrNull()?.guard != null
        val othersTotal = total - (if (hasGuard) 1 else 0)
        val chipBlock = chipHeight + if (othersTotal > 0) chipGap + dot else 0
        val chip = !labels && hasGuard && markerStyle == GuardMarkerStyle.CHIP &&
            height - clearTop(chipBlock) >= chipBlock
        val lead = if (chip) 1 else 0
        val top = clearTop(when {
            labels -> labelHeight
            chip -> chipBlock
            else -> dot
        })
        val rowTop = if (chip) top + chipHeight + chipGap else top
        val iconsReserve = if (labels && letter != null) letter.height + gap else 0
        val available = (height - rowTop - iconsReserve).coerceAtLeast(0)
        val letterReserve = if (letter != null && !labels && top + dot > letterTop) letter.width + gap else 0
        val dotsWidth = (width - letterReserve).coerceAtLeast(0)
        val overflowStart = 1 + events.size
        var visible = lead
        var overflow: androidx.compose.ui.layout.Placeable? = null
        if (total > visible && available >= dot) {
            if (labels) {
                val capacity = minOf(MAX_VISIBLE_EVENTS, (available + gap) / (labelHeight + gap))
                visible = if (total <= capacity) total else (capacity - 1).coerceAtLeast(0)
                if (visible < total) {
                    overflow = children[overflowStart + visible].measure(
                        Constraints(maxWidth = width, maxHeight = labelHeight))
                }
            } else {
                var row = minOf(events.size - lead, (dotsWidth + gap) / (dot + gap))
                if (lead + row < total) {
                    // Reservar el ancho real de +N incluso con cientos de entradas.
                    while (true) {
                        val candidate = children[overflowStart + lead + row].measure(
                            Constraints(maxWidth = dotsWidth, maxHeight = available))
                        if (row == 0 || row * (dot + gap) + candidate.width <= dotsWidth) {
                            overflow = candidate
                            break
                        }
                        row--
                    }
                }
                visible = lead + row
            }
        }
        val markerHeight = if (labels) labelHeight else dot
        val guardChip = if (chip) children[1].measure(Constraints.fixed(width, chipHeight)) else null
        val markers = (lead until visible).map {
            children[1 + it].measure(Constraints.fixed(if (labels) width else dot, markerHeight))
        }
        val row = visible - lead
        val rowWidth = row * dot + (row - 1).coerceAtLeast(0) * gap +
            (overflow?.let { it.width + if (row > 0) gap else 0 } ?: 0)
        layout(width, height) {
            number.placeRelative((width - number.width) / 2, 0)
            letter?.placeRelative(width - inset - letter.width, letterTop)
            if (labels) {
                markers.forEachIndexed { index, marker -> marker.placeRelative(0, top + index * (labelHeight + gap)) }
                overflow?.placeRelative((width - overflow.width) / 2, top + visible * (labelHeight + gap))
            } else {
                guardChip?.placeRelative(0, top)
                val start = (width - letterReserve - rowWidth) / 2
                val lineHeight = maxOf(dot, overflow?.height ?: 0)
                markers.forEachIndexed { index, marker ->
                    marker.placeRelative(start + index * (dot + gap), rowTop + (lineHeight - dot) / 2)
                }
                overflow?.placeRelative(start + row * (dot + gap), rowTop + (lineHeight - overflow.height) / 2)
            }
        }
    }
}

/** Una insignia de esquina: una marca ([markId], con su [mark] del catálogo si sigue en él) o el apunte. */
private data class CornerBadge(val markId: String? = null, val mark: Mark? = null, val reminder: Boolean = false)

/**
 * Insignia de esquina: círculo de color propio con la figura de la marca, el lápiz o la
 * campana adentro. No depende del color de la celda: se ve igual en cualquier día y tema.
 */
@Composable
private fun CornerBadgeIcon(badge: CornerBadge, measurer: androidx.compose.ui.text.TextMeasurer) {
    val tag = when {
        badge.markId != null -> "mark_marker_${badge.markId}"
        badge.reminder -> "reminder_marker"
        else -> "note_marker"
    }
    Spacer(Modifier.testTag(tag).drawWithCache {
        onDrawBehind {
            if (badge.markId != null) drawMarkBadge(badge.mark, measurer) else drawNoteBadge(badge.reminder)
        }
    })
}

/** El círculo gris "+N" con las insignias que no caben. */
@Composable
private fun OverflowBadgeIcon(hidden: Int, measurer: androidx.compose.ui.text.TextMeasurer) {
    Spacer(Modifier.testTag("badge_overflow_$hidden").drawWithCache { onDrawBehind { drawOverflowBadge(hidden, measurer) } })
}

/** El círculo y el número dejan libre la esquina del pago y el feriado. */
internal fun dayNumberCenter(width: Int, hasIndicator: Boolean, inset: Int, dot: Int): Int =
    if (hasIndicator) (width - maxOf(inset, dot) * 3 / 2) / 2 else width / 2

/** Letra del estado: pequeña y sin competir con el número. */
private val StateLetterStyle = androidx.compose.ui.text.TextStyle(
    fontFamily = Inter, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)

@Composable
private fun CalendarEventMarker(event: CalendarEvent, style: GuardMarkerStyle) {
    val guardIcon = event.guard != null && style == GuardMarkerStyle.CHIP
    Layout(
        modifier = Modifier.testTag(event.tag)
            .then(if (event.tag == "holiday_marker" && style == GuardMarkerStyle.ICONS)
                Modifier.graphicsLayer { rotationZ = 45f; scaleX = 0.86f; scaleY = 0.86f } else Modifier)
            .drawWithCache {
            val isDot = size.height <= 6.dp.roundToPx()
            val radius = when {
                isDot && event.tag == "pay_marker" -> size.width / 2
                isDot -> 1.dp.toPx()
                else -> 3.dp.toPx()
            }
            val ring = 1.dp.toPx()
            val icon = minOf(size.height - 4.dp.toPx(), 9.dp.toPx())
            onDrawBehind {
                if (isDot && event.guard != null) {
                    // Mismo espacio que un punto: triángulo arriba de día, abajo de noche.
                    drawGuardTriangle(event.guard, event.color, outline = event.outline, ring = ring)
                    return@onDrawBehind
                }
                // El punto de 6dp se pierde sobre celdas de luminancia parecida;
                // un aro fuera del punto, del color del número, lo separa del fondo.
                if (isDot && event.outline.isSpecified) {
                    drawRoundRect(event.outline, topLeft = Offset(-ring, -ring),
                        size = Size(size.width + ring * 2f, size.height + ring * 2f),
                        cornerRadius = CornerRadius(radius + ring))
                }
                drawRoundRect(event.color, cornerRadius = CornerRadius(radius))
                if (!isDot && guardIcon) {
                    drawGuardSymbol(event.guard, event.onColor,
                        Offset(GuardChipInset.toPx(), (size.height - icon) / 2f), Size(icon, icon))
                }
            }
        },
        content = {
            Text(event.label, color = event.onColor,
                style = CalendarEventLabelStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("event_label"))
            // Celda angosta: "Guar." en vez de "Guardia" cortada con puntos suspensivos.
            if (guardIcon) Text(stringResource(R.string.event_guard_abbrev), color = event.onColor,
                style = CalendarEventLabelStyle, maxLines = 1, overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center)
        }
    ) { children, constraints ->
        // El chip deja a la izquierda el espacio del sol o la luna.
        val iconSpace = if (guardIcon) (GuardChipInset + 9.dp + 1.dp).roundToPx() else 0
        val label = if (constraints.maxHeight > 6.dp.roundToPx()) {
            val textWidth = (constraints.maxWidth - 2.dp.roundToPx() - iconSpace).coerceAtLeast(0)
            val fits = !guardIcon || children[0].maxIntrinsicWidth(constraints.maxHeight) <= textWidth
            children[if (fits) 0 else 1].measure(Constraints(
                minWidth = textWidth, maxWidth = textWidth,
                maxHeight = constraints.maxHeight))
        } else null
        layout(constraints.maxWidth, constraints.maxHeight) {
            label?.placeRelative(iconSpace + (constraints.maxWidth - iconSpace - label.width) / 2,
                (constraints.maxHeight - label.height) / 2)
        }
    }
}

/** Alto del chip de guardia en la celda normal: una línea de texto de 10sp. */
private val GuardChipHeight = 13.dp
private val GuardChipInset = 3.dp
