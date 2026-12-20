package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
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
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.Radius
import io.github.yeiner00.rolendario.ui.theme.ShiftPalette
import io.github.yeiner00.rolendario.ui.theme.ShiftMarkerColors
import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.ui.theme.CalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.stateColors
import io.github.yeiner00.rolendario.ui.theme.stateMarkers
import io.github.yeiner00.rolendario.ui.theme.stateSelection
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import kotlin.math.roundToInt

// Identidad estable para poder omitir las celdas sin cambios al mover la selección.
private val EmptyCounts = DayNoteCounts()

@Composable
internal fun CalendarDaysGrid(
    currentMonth: YearMonth,
    selectedDate: LocalDate,
    config: ShiftConfig,
    isExpanded: Boolean,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    noteCounts: Map<LocalDate, DayNoteCounts> = emptyMap(),
    panelDragState: AnchoredDraggableState<DayPanelAnchor>? = null,
    showPayDates: Boolean = true,
    /** Se aplica a las filas de días (la vista de año mide aquí su zoom). */
    cellsModifier: Modifier = Modifier
) {
    val resources = LocalResources.current
    val daysOfWeek = remember(resources) { resources.getStringArray(R.array.weekdays_short).toList() }
    val selectedBlock = remember(selectedDate, config.base, config.changes) {
        ShiftCalculator.blockContaining(selectedDate, config)
    }
    // No dedicar una sexta fila entera a otro mes si no contiene el período activo.
    val first = remember(currentMonth) { weekStartOf(currentMonth.atDay(1)) }
    val last = currentMonth.atEndOfMonth()
    val intersects = selectedBlock.start <= last && selectedBlock.endInclusive >= currentMonth.atDay(1)
    val prepend = intersects && selectedBlock.start < first && last < first.plusDays(35) &&
        selectedDate < first.plusDays(35)
    val rowCount = if (prepend || last >= first.plusDays(35) ||
        (intersects && selectedBlock.endInclusive >= first.plusDays(35)) ||
        selectedDate in first.plusDays(35)..first.plusDays(41)) 6 else 5
    // Base costosa (turno + feriado) solo depende de mes+config.
    // El detalle del día NO la invalida -> el swipe no recalcula Easter ni parses.
    val holidays = LocalHolidays.current
    val pays = LocalPays.current
    val baseDays = remember(currentMonth, config.base, config.changes, showPayDates, holidays, pays, prepend) {
        val dates = if (prepend) visibleGridDates(currentMonth).map { it.minusWeeks(1) } else visibleGridDates(currentMonth)
        val looks = dayLooks(dates, config)
        List(42) { i ->
            val d = dates[i]
            DayCellData(d, looks[i], holidays.nameOn(d),
                if (showPayDates) pays.nameOn(d) else null)
        }
    }
    // Paleta compartida por tema; el cambio no invalida el cálculo de turnos.
    val appearance = LocalCalendarAppearance.current
    val palette = remember(appearance) { CellPalette(appearance) }
    val selectedRow = remember(baseDays, selectedDate, currentMonth, today) {
        // La misma regla que el modo semana: el mes se recoge en la semana que luego aparece.
        val date = weekFocusDate(selectedDate, currentMonth, today)
        (baseDays.indexOfFirst { it.date == selectedDate }.takeIf { it >= 0 } ?: baseDays.indexOfFirst { it.date == date }) / 7
    }
    val pressedDate = remember { mutableStateOf<LocalDate?>(null) }
    // Todas las marcas comparten el mismo umbral. El tamaño de cada celda decide qué cabe.
    val showEventLabels = remember(panelDragState) {
        derivedStateOf {
            if (panelDragState == null) return@derivedStateOf true
            val anchors = panelDragState.anchors
            val normal = anchors.positionOf(DayPanelAnchor.Normal)
            val expanded = anchors.positionOf(DayPanelAnchor.Expanded)
            val offset = panelDragState.offset
            offset < normal || (expanded > normal && offset >= (normal + expanded) / 2)
        }
    }

    Column(
        modifier = modifier
            .testTag("calendar_grid")
            .semantics {
                contentDescription = resources.getString(R.string.a11y_calendar_month,
                    currentMonth.month.getDisplayName(TextStyle.FULL, appLocale), currentMonth.year)
            }
            // 6dp + 2dp de cada celda = margen común de 8dp con leyenda y panel.
            .padding(horizontal = 6.dp)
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
                    color = if (appearance.isDark) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(GRID_HEADER_GAP))

        CalendarWeekRows(
            selectedRow = selectedRow,
            panelDragState = panelDragState,
            isExpanded = isExpanded,
            modifier = (if (isExpanded) Modifier.weight(1f) else Modifier).then(cellsModifier),
        ) {
            for (row in 0 until rowCount) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val idx = row * 7 + col
                        val (date, look, holidayName, payInfo) = baseDays[idx]
                        val isSelected = date == selectedDate
                        // Selección y colores actualizan el nodo; no deben destruirlo
                        // (se perdían foco, interacción y nodos de layout en cada tap).
                        key(date) {
                            CalendarDayCell(
                                date = date,
                                currentMonth = currentMonth,
                                isSelected = isSelected,
                                isInSelectedBlock = date in selectedBlock,
                                today = today,
                                colors = palette.of(look),
                                dayLabel = look.name,
                                stateLetter = look.letter,
                                holidayName = holidayName,
                                payInfo = payInfo,
                                noteCounts = noteCounts[date] ?: EmptyCounts,
                                showEventLabels = { showEventLabels.value },
                                onDayClick = onDayClick,
                                isExpanded = isExpanded,
                                pressedDate = pressedDate
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Una sola semana a todo el alto disponible: lo mismo que deja el mes recogido
 * con el panel al máximo, para que el modo semana se vea idéntico.
 */
@Composable
internal fun CalendarWeekGrid(
    weekStart: LocalDate,
    currentMonth: YearMonth,
    selectedDate: LocalDate,
    config: ShiftConfig,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    noteCounts: Map<LocalDate, DayNoteCounts> = emptyMap(),
    showPayDates: Boolean = true
) {
    val resources = LocalResources.current
    val daysOfWeek = remember(resources) { resources.getStringArray(R.array.weekdays_short).toList() }
    val holidays = LocalHolidays.current
    val pays = LocalPays.current
    val days = remember(weekStart, config.base, config.changes, showPayDates, holidays, pays) {
        val dates = List(7) { weekStart.plusDays(it.toLong()) }
        val looks = dayLooks(dates, config)
        List(7) { i ->
            val d = dates[i]
            DayCellData(d, looks[i], holidays.nameOn(d),
                if (showPayDates) pays.nameOn(d) else null)
        }
    }
    val appearance = LocalCalendarAppearance.current
    val palette = remember(appearance) { CellPalette(appearance) }
    val selectedBlock = remember(selectedDate, config.base, config.changes) {
        ShiftCalculator.blockContaining(selectedDate, config)
    }
    val pressedDate = remember { mutableStateOf<LocalDate?>(null) }
    Column(
        modifier = modifier
            .testTag("calendar_week")
            .semantics {
                contentDescription = resources.getString(R.string.a11y_calendar_week, weekStart.dayOfMonth,
                    weekStart.month.getDisplayName(TextStyle.FULL, appLocale), weekStart.year)
            }
            .padding(horizontal = 6.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            daysOfWeek.forEach { day ->
                Text(
                    text = day,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (appearance.isDark) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(modifier = Modifier.height(GRID_HEADER_GAP))
        Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
            for ((date, look, holidayName, payInfo) in days) key(date) {
                CalendarDayCell(
                    date = date,
                    currentMonth = currentMonth,
                    isSelected = date == selectedDate,
                    isInSelectedBlock = date in selectedBlock,
                    today = today,
                    colors = palette.of(look),
                    dayLabel = look.name,
                    stateLetter = look.letter,
                    holidayName = holidayName,
                    payInfo = payInfo,
                    noteCounts = noteCounts[date] ?: EmptyCounts,
                    // Los días miden como los del mes con el panel escondido: llevan sus mismas etiquetas.
                    showEventLabels = { true },
                    onDayClick = onDayClick,
                    isExpanded = true,
                    pressedDate = pressedDate
                )
            }
        }
    }
}

/** Recoge las mismas filas hacia la selección: sin reconstruir celdas ni animación extra. */
@Composable
internal fun CalendarWeekRows(
    selectedRow: Int,
    panelDragState: AnchoredDraggableState<DayPanelAnchor>?,
    isExpanded: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(content = content, modifier = modifier.clipToBounds()) { rows, constraints ->
        val width = constraints.maxWidth
        val height = constraints.constrainHeight(if (isExpanded) constraints.maxHeight else width * rows.size / 7)
        // Offset leído en medición: arrastrar no recompone el grid ni sus 42 celdas.
        val normal = panelDragState?.anchors?.positionOf(DayPanelAnchor.Normal) ?: Float.NaN
        val expanded = panelDragState?.anchors?.positionOf(DayPanelAnchor.Expanded) ?: Float.NaN
        val offset = panelDragState?.offset ?: Float.NaN
        val extra = if (normal.isFinite() && expanded > normal && offset.isFinite()) {
            (offset - normal).coerceIn(0f, expanded - normal)
        } else 0f
        val progress = if (expanded > normal) extra / (expanded - normal) else 0f
        val monthRowHeight = (height + extra) / rows.size
        val weekHeight = (height + extra - (expanded - normal)).coerceAtLeast(0f)
        val targetRowHeight = if (progress > 0f) weekHeight else monthRowHeight
        val rowHeight = (monthRowHeight + (targetRowHeight - monthRowHeight) * progress).roundToInt().coerceAtLeast(0)
        // La fila seleccionada permanece entera dentro del recorte incluso
        // si es la última semana: interpolar su posición desde el mes hasta 0.
        val shift = (selectedRow * (rowHeight - monthRowHeight.roundToInt() * (1f - progress))).roundToInt()
        // Conservar las filas compuestas y sus keys; medir solo las que
        // se van a colocar dentro del recorte. Al invertir el gesto vuelven a
        // medirse con sus restricciones actuales, sin recrear las celdas.
        val rowConstraints = Constraints.fixed(width, rowHeight)
        val placeables = Array(rows.size) { row ->
            val y = row * rowHeight - shift
            if (y < height && y + rowHeight > 0) rows[row].measure(rowConstraints) else null
        }
        layout(width, height) {
            placeables.forEachIndexed { row, placeable ->
                // Al tocar una fecha, las filas que no cambian conservan su dibujo.
                placeable?.placeRelativeWithLayer(0, row * rowHeight - shift)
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
    today: LocalDate,
    colors: CellColors,
    dayLabel: String,
    stateLetter: String?,
    holidayName: String?,
    payInfo: String?,
    noteCounts: DayNoteCounts,
    showEventLabels: () -> Boolean,
    onDayClick: (LocalDate) -> Unit,
    isExpanded: Boolean,
    pressedDate: MutableState<LocalDate?>
) {
    val appearance = LocalCalendarAppearance.current
    val bgColor = colors.background
    val textColor = colors.text
    val selectionColor = colors.selection
    val markerColors = colors.markers
    val isCurrentMonth = date.month == currentMonth.month && date.year == currentMonth.year
    val isToday = date == today
    // El período seleccionado conserva su color aunque cruce a otro mes: se ve entero.
    val showsState = isCurrentMonth || isInSelectedBlock
    val borderColor = if (showsState) selectionColor else appearance.selection
    val finalTextColor = if (showsState) textColor else appearance.outsideMonthText
    val baseColor = if (showsState) bgColor else appearance.outsideMonth
    // Seleccionado: número sobre el círculo relleno, con el color que mejor contraste.
    // Se calcula al dibujar y solo la celda que muestra el círculo lo usa.
    val numberOnCircle = remember(borderColor, baseColor) { lazy { numberOnSelection(borderColor, baseColor) } }
    // El dedo apoyado ya muestra la selección: leída solo al dibujar, sin recomponer.
    // Al soltar se confirma con onDayClick; si el gesto pasa a deslizar, vuelve sola.
    // Solo invalidar el dibujo cuando cambia el resultado para esta fecha.
    val showsSelection by remember(pressedDate, date, isSelected) {
        derivedStateOf { pressedDate.value?.let { it == date } ?: isSelected }
    }
    val numberColor = ColorProducer { if (showsSelection) numberOnCircle.value else finalTextColor }
    val periodOutline = markerColors.background
    val numberLineHeight = MaterialTheme.typography.bodyMedium.lineHeight
    // Los textos de TalkBack se arman solo al leer la semántica, nunca al dibujar.
    val resources = LocalResources.current
    val fullDate by remember(date, resources) { lazy {
        resources.getString(R.string.a11y_day_full, date.dayOfMonth,
            date.month.getDisplayName(TextStyle.FULL, appLocale), date.year)
    } }
    // TalkBack nombra cada marca con su horario, en el orden del catálogo: ", guardia de noche 00:00–11:00".
    val catalog = LocalMarkCatalog.current
    val use24 = LocalUse24Hour.current
    val marksDescription = remember(noteCounts.marks, catalog, use24) {
        catalog.sorted(noteCounts.marks) { it.id }.joinToString("") { mark ->
            ", " + catalog.nameOf(mark.id).lowercase(appLocale) + (displayHours(mark.hoursText, use24)?.let { " $it" } ?: "")
        }
    }
    val letter = stateLetter.takeIf { isCurrentMonth }
    val onlyNumber = holidayName == null && payInfo == null && letter == null && noteCounts == EmptyCounts
    // El fondo ya se dibuja redondeado. El recorte adicional protege las insignias
    // de las esquinas cuando el panel se mueve.
    val cellMod = (if (isExpanded) Modifier.weight(1f).fillMaxHeight() else Modifier.weight(1f).aspectRatio(1f))
        .padding(2.dp)
        .then(if (onlyNumber) Modifier else Modifier.clip(Radius.cell))
        .pointerInput(date, pressedDate) {
            // Sin consumir: el pager, el panel y clickable reciben el mismo gesto.
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                // Como Android en contenedores deslizables: el círculo espera un instante a
                // que el gesto se defina. Si en ese tiempo el dedo se suelta (lo confirma
                // onDayClick) o empieza a deslizar, la selección actual no parpadea.
                // Si ya hay movimiento, omitir solo la vista previa. El umbral
                // del clic y el del paginador siguen siendo los de Android.
                val previewSlop = viewConfiguration.touchSlop / 2f
                val settled = withTimeoutOrNull(PRESS_PREVIEW_DELAY_MS) {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed || change.isConsumed ||
                            (change.position - down.position).getDistance() > previewSlop
                        ) return@withTimeoutOrNull
                    }
                }
                if (settled != null) return@awaitEachGesture
                pressedDate.value = date
                try {
                    waitForUpOrCancellation()
                } finally {
                    if (pressedDate.value == date) pressedDate.value = null
                }
            }
        }
        .clickable(
            interactionSource = null,
            indication = null,
            role = Role.Button,
            onClickLabel = resources.getString(R.string.a11y_open_day)
        ) { onDayClick(date) }
        .semantics {
            selected = isSelected
            if (isInSelectedBlock) stateDescription = resources.getString(R.string.a11y_in_selected_block)
            contentDescription = "$fullDate, $dayLabel" +
                (if (isToday) ", " + resources.getString(R.string.a11y_today) else "") +
                (holidayName?.let { ", " + resources.getString(R.string.a11y_holiday, it) } ?: "") +
                (payInfo?.let { ", " + resources.getString(R.string.a11y_pay, payDisplayName(resources, it)) } ?: "") +
                (if (noteCounts.notes + noteCounts.reminders > 0) ", " + resources.getString(R.string.a11y_with_notes) else "") +
                (if (noteCounts.reminders > 0) ", " + resources.getQuantityString(R.plurals.a11y_reminders,
                    noteCounts.reminders, noteCounts.reminders) else "") +
                marksDescription +
                if (isSelected) ", " + resources.getString(R.string.a11y_selected) else ""
        }
    Box(modifier = cellMod) {
        Box(
            modifier = Modifier.fillMaxSize()
                .testTag("day_surface")
                .drawBehind {
                    val radius = CornerRadius(8.dp.toPx())
                    val stroke = 1.dp.toPx()
                    val inset = 2.dp.toPx() + stroke / 2f
                    // Como Google Calendar: selección = círculo relleno detrás del número;
                    // hoy = aro. Hoy seleccionado usa el círculo.
                    val ring = 2.dp.toPx()
                    val numberTop = DAY_CONTENT_PADDING.toPx()
                    val numberHeight = minOf(numberLineHeight.toPx(), size.height - numberTop - 2.dp.toPx()).coerceAtLeast(0f)
                    val centerX = dayNumberCenter(size.width.roundToInt(), holidayName != null || payInfo != null,
                        5.dp.roundToPx(), 6.dp.roundToPx())
                    val center = Offset(centerX.toFloat(), numberTop + numberHeight / 2f)
                    val circle = minOf(numberLineHeight.toPx() / 2f + SELECTION_RADIUS_EXTRA.toPx(),
                        center.x - 3.dp.toPx(), center.y - 3.dp.toPx())
                    drawRoundRect(baseColor, cornerRadius = radius)
                    if (!appearance.flatSurfaces && isInSelectedBlock && size.minDimension > inset * 2f) {
                        drawRoundRect(
                            color = periodOutline,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2f, size.height - inset * 2f),
                            cornerRadius = CornerRadius((radius.x - inset).coerceAtLeast(0f)),
                            style = Stroke(stroke)
                        )
                    }
                    if (circle > 0f) {
                        if (showsSelection) drawCircle(borderColor, circle, center)
                        else if (isToday) drawCircle(borderColor, circle - ring / 2f, center, style = Stroke(ring))
                    }
                }
        ) {
            if (isSelected || isToday) {
                // Marca con el área completa de la celda; el círculo se dibuja en la superficie.
                Box(Modifier.matchParentSize().testTag(if (isToday) "today_marker" else "selection_marker"))
            }
            // El número solo necesita una línea, independientemente de la altura de la fila.
            if (onlyNumber) {
                CalendarDayNumber(
                    date.dayOfMonth.toString(), numberColor,
                    bold = isToday || (appearance.flatSurfaces && isInSelectedBlock),
                    modifier = Modifier.align(Alignment.TopCenter)
                        .padding(top = DAY_CONTENT_PADDING, bottom = 2.dp)
                        .heightIn(max = with(LocalDensity.current) { numberLineHeight.toDp() })
                )
            } else CalendarDayEvents(
                day = date.dayOfMonth.toString(),
                isToday = isToday,
                textColor = finalTextColor,
                numberColorProducer = numberColor,
                payColor = appearance.pay,
                holidayColor = appearance.holiday,
                hasPay = payInfo != null,
                hasHoliday = holidayName != null,
                noteCounts = noteCounts,
                showLabels = showEventLabels,
                emphasizeNumber = appearance.flatSurfaces && isInSelectedBlock,
                outlineColor = finalTextColor,
                cellColor = baseColor,
                noteColor = appearance.note,
                onNoteColor = appearance.onNote,
                guardDayColor = appearance.guardDay,
                guardNightColor = appearance.guardNight,
                contentTop = DAY_CONTENT_PADDING,
                // Fuera del mes la celda es gris y no muestra el estado: tampoco su letra.
                stateLetter = letter,
                modifier = Modifier.fillMaxSize().padding(top = DAY_CONTENT_PADDING, bottom = 2.dp)
            )
            // "nov", "ene": a qué mes pertenece el día vecino. Cede su sitio a las insignias.
            if (!isCurrentMonth && noteCounts == EmptyCounts) {
                val month = remember(date, resources) {
                    resources.getStringArray(R.array.months_short_lower)[date.monthValue - 1]
                }
                BasicText(month, color = { finalTextColor }, maxLines = 1,
                    style = MaterialTheme.typography.labelSmall.merge(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
                        // TalkBack ya lee la fecha completa en la celda.
                        .clearAndSetSemantics { }
                        .layout { measurable, constraints ->
                            val label = measurable.measure(constraints)
                            val free = constraints.maxHeight - DAY_CONTENT_PADDING.roundToPx() - numberLineHeight.roundToPx()
                            layout(label.width, label.height) { if (label.height <= free) label.placeRelative(0, 0) }
                        })
            }
        }
    }
}

/** Espera antes de mover el círculo al dedo apoyado: deja que el pager detecte primero un deslizamiento. */
private const val PRESS_PREVIEW_DELAY_MS = 36L

/** Relleno superior del número; el círculo de selección y el aro de hoy se centran con él. */
private val DAY_CONTENT_PADDING = 7.dp

/** El círculo rodea el número con este margen sobre media línea de texto. */
private val SELECTION_RADIUS_EXTRA = 4.dp

/** Color del número sobre el círculo: el fondo de la celda si contrasta 4.5:1, si no blanco o casi negro. */
internal fun numberOnSelection(fill: Color, cell: Color): Color {
    fun contrast(c: Color) = ShiftPalette.contrastRatio(fill.toArgb(), c.toArgb())
    if (contrast(cell) >= 4.5) return cell
    return listOf(Color.White, Color(0xFF111111)).maxBy(::contrast)
}

private data class DayCellData(val date: LocalDate, val look: DayLook, val holidayName: String?, val payInfo: String?)

/** Fondo, número, selección y contorno de un estado en la celda. */
@Immutable
internal data class CellColors(val background: Color, val text: Color, val selection: Color, val markers: ShiftMarkerColors)

/** Los colores de celda de los seis estados del tema, calculados una vez por tema. */
@Immutable
internal class CellPalette(appearance: CalendarAppearance) {
    private val entries = List(ShiftConfigRules.PALETTE_SIZE * 2) { i ->
        val index = i / 2
        val isWork = i % 2 == 1
        val state = appearance.stateColors(index, isWork)
        CellColors(state.background, state.text, appearance.stateSelection(index, isWork),
            appearance.stateMarkers(index, isWork))
    }

    fun of(look: DayLook): CellColors = of(look.isWork, look.colorIndex)

    fun of(isWork: Boolean, colorIndex: Int): CellColors = entries[colorIndex * 2 + if (isWork) 1 else 0]
}
