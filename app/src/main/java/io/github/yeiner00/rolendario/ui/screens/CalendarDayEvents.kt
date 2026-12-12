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
/** Insignias de esquina en la celda normal; en la celda alta (columna o fila ancha) caben hasta [MAX_WIDE_BADGES]. */
private const val MAX_BADGES = 2
private const val MAX_WIDE_BADGES = 4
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
    val cornerOverflow = (corner.size - 1).coerceIn(0, MAX_WIDE_BADGES - 1)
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
                for (shown in 1..cornerOverflow) OverflowBadgeIcon(corner.size - shown, measurer)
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
        // Con insignias, la celda alta no abre pago y feriado en etiquetas (la leyenda y el
        // panel ya los nombran): siguen siendo puntos y el espacio agranda las insignias.
        val labels = tallCell && !iconStyle
        // Íconos de esquina abajo a la izquierda, dentro de la línea del bloque (2dp).
        val cornerStart = 1 + events.size + minOf(events.size + 1, total)
        val iconGap = 2.dp.roundToPx()
        val inset = 4.dp.roundToPx()
        val bottomMargin = 2.dp.roundToPx()
        // Con insignias, pago y feriado van a la esquina superior derecha, a la misma
        // distancia del borde que las insignias abajo a la izquierda, apilados hacia abajo
        // y fuera del círculo de hoy/selección. Si no caben, vuelven a su fila de siempre.
        val circleRadius = minOf(numberLineHeight.toPx() / 2f + 3.dp.toPx(), width / 2f - 1.dp.toPx())
        val circleRight = (width / 2f + circleRadius + 1.dp.toPx()).toInt()
        val sideRight = width - inset - dot
        val stackGap = 2.dp.roundToPx()
        val side = iconStyle && !labels && total > 0 && circleRight <= sideRight &&
            total * dot + (total - 1) * stackGap <= height
        // Celda alta con insignias: columna de insignias grandes que sube desde la esquina,
        // bajo el círculo y bajo los puntos si estos se quedan en su fila. Si caben menos
        // de dos, vuelven a ser la fila pequeña de siempre.
        val columnTop = if (side || total == 0) circleBase + MarkerTopGap.roundToPx() else clearTop(dot) + dot + gap
        val columnCapacity = if (!tallCell || !iconStyle || corner.isEmpty()) 0
            else ((height - bottomMargin - columnTop + ColumnGap.roundToPx()) /
                (TallCornerIconSize.roundToPx() + ColumnGap.roundToPx())).coerceAtMost(MAX_WIDE_BADGES)
        val column = columnCapacity >= MAX_BADGES
        val icon = (if (column) TallCornerIconSize else CornerIconSize).roundToPx()
        // Dos insignias como mucho; en la celda alta, las que quepan junto a la letra del estado (3 o 4)
        // o, con la columna, las que quepan de alto.
        val letterWidth = if (stateLetter == null) 0 else children.last().maxIntrinsicWidth(height) + gap
        val badgeCapacity = when {
            column -> columnCapacity
            !tallCell -> MAX_BADGES
            else -> ((width - inset * 2 - letterWidth + iconGap) / (icon + iconGap)).coerceIn(MAX_BADGES, MAX_WIDE_BADGES)
        }
        val shownBadges = if (corner.size <= badgeCapacity) corner.size else badgeCapacity - 1
        val hiddenBadges = corner.size - shownBadges
        val placedBadges = shownBadges + if (hiddenBadges > 0) 1 else 0
        val iconsWidth = if (placedBadges == 0) 0 else if (column) icon else placedBadges * icon + (placedBadges - 1) * iconGap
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
        // Con íconos, la fila de puntos los comparte: íconos a la izquierda, puntos después.
        val top = clearTop(when {
            labels -> labelHeight
            chip -> chipBlock
            else -> dot
        })
        // Los íconos van siempre abajo en la esquina; los puntos, en su fila de siempre.
        // Solo si en una celda baja ambos se cruzan, los puntos se corren a la derecha.
        val iconsTop = height - bottomMargin - icon
        val shareRow = !labels && !column && corner.isNotEmpty() && top + dot > iconsTop
        val rowTop = if (chip) top + chipHeight + chipGap else top
        // La letra del estado va abajo a la derecha, en la misma línea que los íconos.
        val letter = if (stateLetter == null) null else children.last().measure(Constraints(maxWidth = width, maxHeight = height))
        val letterTop = height - bottomMargin - (letter?.height ?: 0)
        val iconsReserve = if (labels && (corner.isNotEmpty() || letter != null)) icon + bottomMargin + gap else 0
        val available = (height - rowTop - iconsReserve).coerceAtLeast(0)
        val dotsStart = if (shareRow) inset + iconsWidth + gap else 0
        val letterReserve = if (letter != null && !labels && top + dot > letterTop) letter.width + gap else 0
        val dotsWidth = (width - dotsStart - (if (shareRow) inset else 0) - letterReserve).coerceAtLeast(0)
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
        if (side) {
            visible = total
            overflow = null
        }
        val markerHeight = if (labels) labelHeight else dot
        val guardChip = if (chip) children[1].measure(Constraints.fixed(width, chipHeight)) else null
        val markers = (lead until visible).map {
            children[1 + it].measure(Constraints.fixed(if (labels) width else dot, markerHeight))
        }
        val icons = (0 until shownBadges).map { children[cornerStart + it].measure(Constraints.fixed(icon, icon)) } +
            listOfNotNull(if (hiddenBadges == 0) null
                else children[cornerStart + corner.size + shownBadges - 1].measure(Constraints.fixed(icon, icon)))
        val row = visible - lead
        val rowWidth = row * dot + (row - 1).coerceAtLeast(0) * gap +
            (overflow?.let { it.width + if (row > 0) gap else 0 } ?: 0)
        // En fila, de izquierda a derecha; en columna, la primera abajo y las demás hacia arriba.
        val columnStep = icon + ColumnGap.roundToPx()
        fun iconX(index: Int) = if (column) inset else inset + index * (icon + iconGap)
        fun iconY(index: Int) = if (column) iconsTop - index * columnStep else iconsTop
        layout(width, height) {
            number.placeRelative((width - number.width) / 2, 0)
            letter?.placeRelative(width - inset - letter.width, letterTop)
            if (labels) {
                markers.forEachIndexed { index, marker -> marker.placeRelative(0, top + index * (labelHeight + gap)) }
                overflow?.placeRelative((width - overflow.width) / 2, top + visible * (labelHeight + gap))
                icons.forEachIndexed { index, it -> it.placeRelative(iconX(index), iconY(index)) }
            } else if (side) {
                val x = sideRight
                val y = inset - contentTop.roundToPx()
                markers.forEachIndexed { index, marker -> marker.placeRelative(x, y + index * (dot + stackGap)) }
                icons.forEachIndexed { index, it -> it.placeRelative(iconX(index), iconY(index)) }
            } else {
                guardChip?.placeRelative(0, top)
                val start = if (shareRow) dotsStart else (width - letterReserve - rowWidth) / 2
                val lineHeight = maxOf(dot, overflow?.height ?: 0)
                markers.forEachIndexed { index, marker ->
                    marker.placeRelative(start + index * (dot + gap), rowTop + (lineHeight - dot) / 2)
                }
                overflow?.placeRelative(start + row * (dot + gap), rowTop + (lineHeight - overflow.height) / 2)
                icons.forEachIndexed { index, it -> it.placeRelative(iconX(index), iconY(index)) }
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

private val CornerIconSize = 13.dp
/** Insignias de la celda alta (mes con el panel abajo y semana): más grandes, en columna. */
private val TallCornerIconSize = 17.dp
private val ColumnGap = 2.dp

/** Letra del estado: pequeña y sin competir con el número. */
private val StateLetterStyle = androidx.compose.ui.text.TextStyle(
    fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)

@Composable
private fun CalendarEventMarker(event: CalendarEvent, style: GuardMarkerStyle) {
    val guardIcon = event.guard != null && style == GuardMarkerStyle.CHIP
    Layout(
        modifier = Modifier.testTag(event.tag).drawWithCache {
            val isDot = size.height <= 6.dp.toPx()
            val radius = if (isDot) 1.dp.toPx() else 3.dp.toPx()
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
