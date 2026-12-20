package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.toArgb
import io.github.yeiner00.rolendario.ui.theme.ShiftPalette
import io.github.yeiner00.rolendario.ui.theme.stateLegendColor
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.stateDescription
import io.github.yeiner00.rolendario.ui.anim.rememberReducedMotion
import io.github.yeiner00.rolendario.ui.theme.popupBorder
import io.github.yeiner00.rolendario.ui.theme.popupContainerColor
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import io.github.yeiner00.rolendario.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import java.time.temporal.ChronoUnit
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.Radius
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.ui.theme.holidayCardColors
import io.github.yeiner00.rolendario.ui.theme.payCardColors
import java.time.LocalDate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

// El punto medio no puede quedar solo al principio o al final de una línea.
private const val DETAIL_SEPARATOR = "\u00A0·\u00A0"

@Composable
internal fun DayDetailPanel(
    selectedDate: LocalDate,
    config: ShiftConfig,
    modifier: Modifier = Modifier,
    scrollEnabled: Boolean = true,
    notes: List<DayNote> = emptyList(),
    notesLoading: Boolean = false,
    notesError: Boolean = false,
    onAddNote: (DayEntry) -> Unit = {},
    onEditNote: (DayNote) -> Unit = {},
    onRetryNotes: () -> Unit = {},
    showPayDates: Boolean = true,
    today: LocalDate? = null
) {
    val appearance = LocalCalendarAppearance.current
    val catalog = LocalMarkCatalog.current
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val holidayColors = remember(appearance, surface, onSurface) { appearance.holidayCardColors(surface, onSurface) }
    val payColors = remember(appearance, surface, onSurface) { appearance.payCardColors(surface, onSurface) }
    val use24 = LocalUse24Hour.current
    val resources = LocalResources.current
    val dateLabel = remember(selectedDate, today, resources) {
        shortDayLabel(resources, selectedDate, (today ?: LocalDate.now()).year)
    }
    val relative = today?.let { relativeDayLabel(resources, selectedDate, it, compact = true)
        ?: stringResource(R.string.day_today) }
    val segment = remember(selectedDate, config) { ShiftCalculator.stateAt(selectedDate, config).segment }
    val shiftLabel = remember(selectedDate, config, resources, use24) {
        val block = ShiftCalculator.blockContaining(selectedDate, config)
        val first = block.start
        val last = block.endInclusive
        val months = resources.getStringArray(R.array.months_short_lower)
        val from = if (first.month == last.month && first.year == last.year) first.dayOfMonth.toString()
            else "${first.dayOfMonth}\u00A0${months[first.monthValue - 1]}"
        val to = "${last.dayOfMonth}\u00A0${months[last.monthValue - 1]}"
        listOfNotNull(
            config.nameOf(segment), hoursLabel(segment.hours, use24)?.replace(' ', '\u00A0'),
            if (first == last) to else resources.getString(R.string.block_dates, from, to),
            resources.getString(R.string.block_progress,
                ChronoUnit.DAYS.between(first, selectedDate) + 1, ChronoUnit.DAYS.between(first, last) + 1)
            // Con letra grande pasa a otra línea entre datos, nunca dentro de uno.
        ).joinToString("\u00A0· ")
    }

    val holidays = LocalHolidays.current
    val holidayName = remember(selectedDate, holidays) { holidays.nameOn(selectedDate) }
    val pays = LocalPays.current
    val payInfo = remember(selectedDate, showPayDates, pays, resources) {
        if (showPayDates) pays.nameOn(selectedDate)?.let { payDisplayName(resources, it) } else null
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("day_detail_panel")
            .padding(horizontal = Spacing.gutter, vertical = Spacing.xs),
        colors = CardDefaults.cardColors(
            containerColor = surface
        ),
        shape = Radius.panel,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(Spacing.panelInset)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Spacing.s),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().testTag("day_detail_header"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(dateLabel, style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 19.sp, letterSpacing = (-.5).sp, lineBreak = LineBreak.Heading),
                            color = onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false).testTag("day_detail_date"))
                        if (relative != null) Text(relative, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    val shiftStyle = MaterialTheme.typography.bodySmall.copy(letterSpacing = (-.2).sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val accent = appearance.stateLegendColor(segment.colorIndex(), segment.isWork)
                        val visible = if (ShiftPalette.contrastRatio(accent.toArgb(), surface.toArgb()) >= 3.0) accent
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        // Centrado en la primera línea.
                        Box(Modifier.height(with(LocalDensity.current) { shiftStyle.lineHeight.toDp() }),
                            contentAlignment = Alignment.Center) {
                            Box(Modifier.size(9.dp).background(visible, RoundedCornerShape(2.dp)))
                        }
                        Text(shiftLabel, style = shiftStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("day_detail_shift"))
                    }
                }
                AddDayEntryButton(onAdd = onAddNote, registered = remember(notes) { notes.mapNotNullTo(HashSet()) { it.markId } })
            }

            Spacer(Modifier.height(Spacing.s))
            val holidayRow: @Composable (Modifier, Int) -> Unit = { rowModifier, lines ->
                DayNoticeRow(holidayName.orEmpty(), stringResource(R.string.legend_holiday), holidayColors.icon,
                    diamond = true, maxLines = lines, modifier = rowModifier.testTag("holiday_card"))
            }
            val payRow: @Composable (Modifier, Int) -> Unit = { rowModifier, lines ->
                DayNoticeRow(payInfo.orEmpty(), stringResource(R.string.a11y_salary_pay), payColors.icon,
                    diamond = false, maxLines = lines, modifier = rowModifier.testTag("pay_card"))
            }
            // Con el panel a media altura, más de dos cosas van en dos columnas; abierto, la lista con detalles.
            val entries = notes.size + (if (holidayName != null) 1 else 0) + if (payInfo != null) 1 else 0
            val compact = !scrollEnabled && entries > 2 && !notesLoading && !notesError
            val scrollState = rememberLazyListState()
            val contentModifier = Modifier.fillMaxWidth().weight(1f).testTag("day_notes_content")
            if (holidayName == null && payInfo == null && notes.isEmpty() && !notesLoading && !notesError) {
                Box(contentModifier, contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.day_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("day_empty_message")
                    )
                }
            } else if (compact) CompactDayEntries(
                notices = listOfNotNull(
                    holidayRow.takeIf { holidayName != null }, payRow.takeIf { payInfo != null }
                ),
                notes = remember(notes, catalog) { dayEntryOrder(notes, catalog) },
                onEditNote = onEditNote, modifier = contentModifier
            ) else LazyColumn(
                state = scrollState,
                userScrollEnabled = scrollEnabled,
                modifier = contentModifier,
                verticalArrangement = DayEntriesArrangement
            ) {
                if (holidayName != null) item(key = "holiday", contentType = "notice") { holidayRow(Modifier.padding(vertical = 4.dp), 2) }
                if (payInfo != null) item(key = "pay", contentType = "notice") { payRow(Modifier.padding(vertical = 4.dp), 2) }
                dayNotesItems(notes, notesLoading, notesError, onRetryNotes, onEditNote, catalog)
            }
        }
    }
}

/** Centra lo poco que haya, sin dejar un hueco grande arriba cuando el panel está abierto. */
private object DayEntriesArrangement : Arrangement.Vertical {
    override val spacing = Spacing.xs
    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        val gap = spacing.roundToPx()
        val used = sizes.sum() + gap * (sizes.size - 1).coerceAtLeast(0)
        var y = ((totalSize - used) / 2).coerceIn(0, 20.dp.roundToPx())
        sizes.forEachIndexed { i, size -> outPositions[i] = y; y += size + gap }
    }
}

/** Feriado o pago del día, con la misma figura que lo señala en la celda y en la leyenda. */
@Composable
private fun DayNoticeRow(text: String, kind: String, color: Color, diamond: Boolean, maxLines: Int, modifier: Modifier = Modifier) {
    // Una sola parada de TalkBack: "Feriado, Navidad".
    Row(modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(16.dp).semantics { contentDescription = kind }, contentAlignment = Alignment.Center) {
            Box(if (diamond) Modifier.size(8.dp).rotate(45f).background(color, RoundedCornerShape(1.5.dp))
                else Modifier.size(10.dp).background(color, CircleShape))
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface,
            maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}

private const val COMPACT_ROWS = 3

/** Hasta seis cosas del día en dos columnas, solo con su nombre; las demás se cuentan en "+N más". */
@Composable
private fun CompactDayEntries(
    notices: List<@Composable (Modifier, Int) -> Unit>,
    notes: List<DayNote>,
    onEditNote: (DayNote) -> Unit,
    modifier: Modifier
) {
    val capacity = COMPACT_ROWS * 2
    val total = notices.size + notes.size
    val shown = if (total > capacity) capacity - 1 else total
    val cells: List<@Composable (Modifier) -> Unit> = buildList {
        notices.forEach { notice -> add { notice(it.padding(vertical = 2.dp), 1) } }
        notes.take(shown - notices.size).forEach { note -> add { CompactDayNote(note, onEditNote, it) } }
        if (total > shown) add {
            Text(stringResource(R.string.day_more_entries, total - shown), it.testTag("day_more_entries").padding(vertical = 2.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Column(modifier, verticalArrangement = Arrangement.SpaceEvenly) {
        cells.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                pair.forEach { cell -> cell(Modifier.weight(1f)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/**
 * Botón + del día. Sin marcas en el catálogo abre el apunte directo; con marcas, un menú con
 * «Apunte» y cada marca en el orden del catálogo. Las que el día ya tiene llevan una marca
 * de verificación a la derecha: tocarlas abre su registro para cambiarlo.
 */
@Composable
private fun AddDayEntryButton(onAdd: (DayEntry) -> Unit, registered: Set<String> = emptySet()) {
    val appearance = LocalCalendarAppearance.current
    val marks = LocalMarkCatalog.current.marks
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilledTonalButton(
            onClick = { if (marks.isEmpty()) onAdd(DayEntry.Note) else expanded = true },
            shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = appearance.add,
                contentColor = appearance.onAdd
            ),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(44.dp)
                .testTag("add_day_note")
        ) {
            Icon(
                painter = painterResource(R.drawable.symbol_add),
                contentDescription = stringResource(if (marks.isEmpty()) R.string.a11y_add_note else R.string.a11y_add_note_or_mark),
                modifier = Modifier.size(24.dp)
            )
        }
        // Menú propio en lugar de DropdownMenu: siempre se abre arriba del botón,
        // alineado a su borde derecho, aunque abajo haya espacio.
        if (expanded && marks.isNotEmpty()) Popup(
            popupPositionProvider = remember { AboveAnchorPositionProvider() },
            onDismissRequest = { expanded = false },
            properties = PopupProperties(focusable = true)
        ) {
            fun pick(entry: DayEntry) { expanded = false; onAdd(entry) }
            val addToDay = stringResource(R.string.a11y_add_to_day)
            val alreadyRegistered = stringResource(R.string.a11y_already_registered)
            // Crece desde la esquina del botón; con animaciones desactivadas aparece ya abierto.
            val reducedMotion = rememberReducedMotion()
            val shown = remember { MutableTransitionState(reducedMotion) }.apply { targetState = true }
            AnimatedVisibility(
                visibleState = shown,
                enter = fadeIn(tween(120)) + scaleIn(tween(160), initialScale = 0.9f,
                    transformOrigin = TransformOrigin(1f, 1f))
            ) {
                Surface(
                    shape = Radius.control,
                    color = popupContainerColor(),
                    shadowElevation = 3.dp,
                    tonalElevation = 3.dp,
                    // Mismo tono que el panel: en temas oscuros el borde lo separa de él.
                    border = popupBorder(),
                    modifier = Modifier.semantics { paneTitle = addToDay }.testTag("add_entry_menu")
                ) {
                    // Con muchas marcas el menú se desplaza en vez de salirse de la pantalla.
                    Column(Modifier.width(IntrinsicSize.Max).verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.entry_note)) },
                            // Con el color del apunte, como cada marca lleva el suyo.
                            leadingIcon = { Icon(painterResource(R.drawable.symbol_edit), contentDescription = null,
                                tint = noteGlyphColor(reminder = false, dark = appearance.isDark),
                                modifier = Modifier.size(20.dp)) },
                            onClick = { pick(DayEntry.Note) },
                            modifier = Modifier.testTag("add_entry_note")
                        )
                        marks.forEach { mark ->
                            val has = mark.id in registered
                            DropdownMenuItem(
                                text = { Text(mark.name) },
                                leadingIcon = { MarkGlyph(mark, size = 20.dp) },
                                trailingIcon = if (has) { {
                                    Icon(painterResource(R.drawable.symbol_check), contentDescription = null,
                                        modifier = Modifier.size(18.dp).testTag("add_entry_registered_${mark.id}"))
                                } } else null,
                                onClick = { pick(DayEntry.MarkEntry(mark.id)) },
                                modifier = Modifier.testTag("add_entry_mark_${mark.id}").semantics {
                                    if (has) stateDescription = alreadyRegistered
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Coloca el menú encima del ancla, alineado a su borde derecho y dentro de la ventana. */
internal class AboveAnchorPositionProvider : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize
    ): IntOffset {
        // Solo se limita por la izquierda: en horizontal, windowSize descuenta el recorte de la
        // cámara pero el ancla no, y limitar por la derecha corría el menú ~25dp del botón.
        val x = (anchorBounds.right - popupContentSize.width).coerceAtLeast(0)
        val above = anchorBounds.top - popupContentSize.height
        val y = if (above >= 0) above else anchorBounds.bottom
        return IntOffset(x, y)
    }
}
