package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import com.example.data.entity.ShiftConfig
import com.example.ui.calendar.DayPanelAnchor
import com.example.ui.anim.rememberReducedMotion
import com.example.ui.theme.LocalCalendarAppearance
import com.example.ui.theme.DayNotePalette
import com.example.ui.theme.ShiftMarkerColors
import com.example.ui.theme.oppositeShiftColors
import com.example.utils.CRHolidayConfig
import com.example.utils.PayDayConfig
import com.example.utils.ShiftCalculator
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import kotlin.math.roundToInt

@Composable
internal fun CalendarDaysGrid(
    currentMonth: YearMonth,
    selectedDate: LocalDate,
    config: ShiftConfig,
    isExpanded: Boolean,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    notedDates: Set<LocalDate> = emptySet(),
    panelDragState: AnchoredDraggableState<DayPanelAnchor>? = null
) {
    val daysOfWeek = remember(Unit) { listOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb") }
    // Base costosa (turno + feriado) solo depende de mes+config.
    // El detalle del día NO la invalida -> el swipe no recalcula Easter ni parses.
    val baseDays = remember(currentMonth, config.workDays, config.freeDays, config.referenceDate, config.referenceType) {
        val firstDay = LocalDate.of(currentMonth.year, currentMonth.month, 1)
        val startOfWeekOffset = firstDay.dayOfWeek.value % 7
        val startGridDate = firstDay.minusDays(startOfWeekOffset.toLong())
        val dates = List(42) { index -> startGridDate.plusDays(index.toLong()) }
        val isWorkList = ShiftCalculator.calculateGridIsWork(dates, config)
        List(42) { i ->
            val d = dates[i]
            DayCellData(d, isWorkList[i], CRHolidayConfig.getHolidayForDate(d), PayDayConfig.getPayInfo(d))
        }
    }
    // Paleta compartida por tema; el cambio no invalida el cálculo de turnos.
    val appearance = LocalCalendarAppearance.current
    val workMarkers = remember(appearance) { appearance.oppositeShiftColors(isWork = true) }
    val freeMarkers = remember(appearance) { appearance.oppositeShiftColors(isWork = false) }
    val reducedMotion = rememberReducedMotion()
    val selectedBlock = remember(selectedDate, config.workDays, config.freeDays, config.referenceDate, config.referenceType) {
        ShiftCalculator.blockContaining(selectedDate, config)
    }
    val selectedRow = remember(baseDays, selectedDate, currentMonth) {
        // También conserva la semana al tocar un día adyacente al mes.
        val date = if (selectedDate >= baseDays.first().date && selectedDate <= baseDays.last().date) {
            selectedDate
        } else currentMonth.atDay(minOf(selectedDate.dayOfMonth, currentMonth.lengthOfMonth()))
        baseDays.indexOfFirst { it.date == date } / 7
    }

    Column(
        modifier = modifier
            .testTag("calendar_grid")
            .semantics {
                contentDescription = "Calendario de ${currentMonth.month.getDisplayName(TextStyle.FULL, localeCR)} de ${currentMonth.year}"
            }
            .padding(horizontal = 4.dp)
    ) {
        // Week days row
        Row(modifier = Modifier.fillMaxWidth()) {
            daysOfWeek.forEach { day ->
                Text(
                    text = day,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (appearance.isDark) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        CalendarWeekRows(
            selectedRow = selectedRow,
            panelDragState = panelDragState,
            isExpanded = isExpanded,
            modifier = if (isExpanded) Modifier.weight(1f) else Modifier,
        ) {
            for (row in 0 until 6) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val idx = row * 7 + col
                        val (date, isWork, holidayName, payInfo) = baseDays[idx]
                        val isSelected = date == selectedDate
                        // Selección y colores actualizan el nodo; no deben destruirlo
                        // (se perdían foco, interacción y nodos de layout en cada tap).
                        key(date) {
                            CalendarDayCell(
                                date = date,
                                currentMonth = currentMonth,
                                isSelected = isSelected,
                                isInSelectedBlock = date in selectedBlock,
                                reducedMotion = reducedMotion,
                                today = today,
                                bgColor = if (isWork) appearance.work else appearance.free,
                                textColor = if (isWork) appearance.workText else appearance.freeText,
                                markerColors = if (isWork) workMarkers else freeMarkers,
                                dayLabel = if (isWork) config.workLabel else config.freeLabel,
                                holidayName = holidayName,
                                payInfo = payInfo,
                                hasNote = date in notedDates,
                                onDayClick = onDayClick,
                                isExpanded = isExpanded
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Recoge las mismas filas hacia la selección: sin reconstruir celdas ni animación extra. */
@Composable
private fun CalendarWeekRows(
    selectedRow: Int,
    panelDragState: AnchoredDraggableState<DayPanelAnchor>?,
    isExpanded: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier.clipToBounds()) { rows, constraints ->
        val width = constraints.maxWidth
        val height = constraints.constrainHeight(if (isExpanded) constraints.maxHeight else width * 6 / 7)
        // Offset leído en medición: arrastrar no recompone el grid ni sus 42 celdas.
        val normal = panelDragState?.anchors?.positionOf(DayPanelAnchor.Normal) ?: Float.NaN
        val expanded = panelDragState?.anchors?.positionOf(DayPanelAnchor.Expanded) ?: Float.NaN
        val offset = panelDragState?.offset ?: Float.NaN
        val extra = if (normal.isFinite() && expanded > normal && offset.isFinite()) {
            (offset - normal).coerceIn(0f, expanded - normal)
        } else 0f
        val progress = if (expanded > normal) extra / (expanded - normal) else 0f
        val monthRowHeight = (height + extra) / 6f
        val weekHeight = (height + extra - (expanded - normal)).coerceAtLeast(0f)
        val targetRowHeight = if (progress > 0f) weekHeight else monthRowHeight
        val rowHeight = (monthRowHeight + (targetRowHeight - monthRowHeight) * progress).roundToInt().coerceAtLeast(0)
        val placeables = rows.map { it.measure(Constraints.fixed(width, rowHeight)) }
        // La fila seleccionada permanece entera dentro del recorte incluso
        // si es la última semana: interpolar su posición desde el mes hasta 0.
        val shift = (selectedRow * (rowHeight - monthRowHeight.roundToInt() * (1f - progress))).roundToInt()
        layout(width, height) {
            placeables.forEachIndexed { row, placeable ->
                val y = row * rowHeight - shift
                // Las filas fuera del recorte tampoco reciben toques/foco accesible.
                if (y < height && y + rowHeight > 0) placeable.placeRelative(0, y)
            }
        }
    }
}

@Composable
private fun RowScope.CalendarDayCell(
    date: LocalDate,
    currentMonth: YearMonth,
    isSelected: Boolean,
    isInSelectedBlock: Boolean,
    reducedMotion: Boolean,
    today: LocalDate,
    bgColor: Color,
    textColor: Color,
    markerColors: ShiftMarkerColors,
    dayLabel: String,
    holidayName: String?,
    payInfo: String?,
    hasNote: Boolean,
    onDayClick: (LocalDate) -> Unit,
    isExpanded: Boolean
) {
    val appearance = LocalCalendarAppearance.current
    val isCurrentMonth = date.month == currentMonth.month && date.year == currentMonth.year
    val isToday = date == today
    val finalTextColor = if (isCurrentMonth) textColor else appearance.outsideMonthText
    val hasHolidayDot = holidayName != null
    val hasPayBadge = payInfo != null
    val blockEmphasis = animateFloatAsState(
        targetValue = if (isInSelectedBlock) 1f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 150),
        label = "shiftBlockEmphasis"
    )
    val selectionScale = animateFloatAsState(
        targetValue = if (isSelected) 0.96f else 1f,
        animationSpec = tween(if (reducedMotion) 0 else 150),
        label = "daySelectionPress"
    )
    val baseColor = if (isCurrentMonth) bgColor else appearance.outsideMonth
    val periodOutline = if (isCurrentMonth) markerColors.background else markerColors.outsideMonthOutline
    val numberStyle = MaterialTheme.typography.bodyMedium
    val circleSize = with(LocalDensity.current) { (numberStyle.lineHeight.toDp() + 6.dp).coerceAtLeast(26.dp) }
    val fullDate = remember(date) {
        "Día ${date.dayOfMonth}, ${date.month.getDisplayName(TextStyle.FULL, localeCR)} de ${date.year}"
    }
    // Caja y toque completos; solo la superficie interior cambia de escala.
    val cellMod = (if (isExpanded) Modifier.weight(1f).fillMaxHeight() else Modifier.weight(1f).aspectRatio(1f))
        .padding(1.5.dp)
        .clip(RoundedCornerShape(4.dp))
        .clickable(role = Role.Button, onClickLabel = "Ver detalle del día") { onDayClick(date) }
        .semantics {
            selected = isSelected
            if (isInSelectedBlock) stateDescription = "En el bloque seleccionado"
            contentDescription = "$fullDate, $dayLabel" +
                (if (isToday) ", hoy" else "") +
                (holidayName?.let { ", feriado $it" } ?: "") +
                (payInfo?.let { ", pago $it" } ?: "") +
                (if (hasNote) ", con notas" else "") +
                if (isSelected) ", seleccionado" else ""
        }
    Box(modifier = cellMod) {
        Box(
            modifier = Modifier.fillMaxSize()
                .graphicsLayer {
                    scaleX = selectionScale.value
                    scaleY = selectionScale.value
                }
                .testTag("day_surface")
                .drawWithCache {
                    val radius = CornerRadius(4.dp.toPx())
                    val stroke = 0.75.dp.toPx()
                    val inset = 2.dp.toPx() + stroke / 2f
                    val shadowDepth = minOf(4.dp.toPx(), size.minDimension / 4f).coerceAtLeast(0.1f)
                    val topShade = Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.24f), Color.Transparent), endY = shadowDepth
                    )
                    val sideShade = Brush.horizontalGradient(
                        listOf(Color.Black.copy(alpha = 0.12f), Color.Transparent), endX = shadowDepth
                    )
                    onDrawBehind {
                        drawRoundRect(baseColor, cornerRadius = radius)
                        val pressed = ((1f - selectionScale.value) / 0.04f).coerceIn(0f, 1f)
                        if (pressed > 0f) {
                            // Sombra solo en los bordes: el centro conserva el contraste del texto.
                            drawRoundRect(topShade, cornerRadius = radius, alpha = pressed)
                            drawRoundRect(sideShade, cornerRadius = radius, alpha = pressed)
                        }
                        if (blockEmphasis.value > 0f && size.minDimension > inset * 2f) {
                            drawRoundRect(
                                color = periodOutline.copy(alpha = blockEmphasis.value),
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - inset * 2f, size.height - inset * 2f),
                                cornerRadius = CornerRadius((radius.x - inset).coerceAtLeast(0f)),
                                style = Stroke(stroke)
                            )
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier.align(Alignment.Center).padding(bottom = if (hasHolidayDot) 10.dp else 0.dp),
                contentAlignment = Alignment.Center
            ) {
                val todayModifier = if (isToday) Modifier
                    .defaultMinSize(minWidth = circleSize, minHeight = circleSize)
                    .drawBehind { drawCircle(markerColors.background) }
                    .testTag("today_marker") else Modifier
                Box(modifier = todayModifier, contentAlignment = Alignment.Center) {
                    Text(
                        text = date.dayOfMonth.toString(),
                        fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isToday) markerColors.content else finalTextColor,
                        style = numberStyle,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
            if (hasHolidayDot) {
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)) {
                    HolidayMarker()
                }
            }
            if (hasNote) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 3.dp, start = 4.dp)
                        .testTag("note_marker")
                        .size(6.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(Color(DayNotePalette.AccentArgb))
                )
            }
            if (hasPayBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 3.dp, end = 4.dp)
                        .testTag("pay_marker")
                        .size(6.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(appearance.pay)
                )
            }
        }
    }
}

@Composable
private fun HolidayMarker() {
    Box(
        modifier = Modifier
            .size(6.dp)
            .testTag("holiday_marker")
            .clip(CircleShape)
            .background(LocalCalendarAppearance.current.holiday)
    )
}

private data class DayCellData(val date: LocalDate, val isWork: Boolean, val holidayName: String?, val payInfo: String?)
