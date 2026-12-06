package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.stateDescription
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.ui.anim.rememberReducedMotion
import io.github.yeiner00.rolendario.ui.theme.popupContainerColor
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.utils.CRHolidayConfig
import io.github.yeiner00.rolendario.utils.PayDayConfig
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

@Composable
internal fun DayDetailPanel(
    selectedDate: LocalDate,
    config: ShiftConfig,
    modifier: Modifier = Modifier,
    scrollEnabled: Boolean = true,
    notes: List<DayNote> = emptyList(),
    notesLoading: Boolean = false,
    notesError: Boolean = false,
    onAddNote: (DayEntryKind) -> Unit = {},
    onEditNote: (DayNote) -> Unit = {},
    onRetryNotes: () -> Unit = {},
    showPayDates: Boolean = true,
    today: LocalDate? = null
) {
    val appearance = LocalCalendarAppearance.current
    // Mismo tono que los días de otro mes: más sobrio, deja el protagonismo al calendario.
    val surface = appearance.outsideMonth
    val onSurface = MaterialTheme.colorScheme.onSurface
    val holidayColors = remember(appearance, surface, onSurface) { appearance.holidayCardColors(surface, onSurface) }
    val payColors = remember(appearance, surface, onSurface) { appearance.payCardColors(surface, onSurface) }
    // El turno del día (el nombre de la leyenda) es lo primero que se busca al abrirlo.
    val shiftLabel = remember(selectedDate, config) {
        if (ShiftCalculator.isWorkDay(selectedDate, config)) config.workLabel else config.freeLabel
    }
    // "Lunes 30 nov · En 20 días · Bravo": fecha corta y, en gris, su distancia a hoy y su turno.
    // Todo en un mismo texto: con letra grande pasa a dos líneas en vez de cortarse.
    // Sin transparencia: con alpha bajaba de 4.5:1 en los temas claros.
    val relativeColor = MaterialTheme.colorScheme.onSurfaceVariant
    val relativeSize = MaterialTheme.typography.labelLarge.fontSize
    val formattedDate = remember(selectedDate, today, shiftLabel, relativeColor, relativeSize) {
        buildAnnotatedString {
            append(shortDayLabel(selectedDate, (today ?: LocalDate.now()).year))
            if (today != null) {
                withStyle(SpanStyle(color = relativeColor, fontSize = relativeSize, fontWeight = FontWeight.Normal)) {
                    append("  ·  ")
                    append(relativeDayLabel(selectedDate, today) ?: "Hoy")
                    append("  ·  ")
                    append(shiftLabel)
                }
            }
        }
    }

    val holidayName = remember(selectedDate) { CRHolidayConfig.getHolidayForDate(selectedDate) }
    val payInfo = remember(selectedDate, showPayDates) {
        if (showPayDates) PayDayConfig.getPayInfo(selectedDate) else null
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
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).testTag("day_detail_date")
                )
                AddDayEntryButton(onAdd = onAddNote, currentGuard = notes.firstNotNullOfOrNull { it.guardShift })
            }

            // Mismo aire arriba y abajo de la línea; sin línea en OLED, el mismo alto total.
            if (appearance.flatSurfaces) Spacer(Modifier.height(Spacing.s * 2 + 1.dp))
            else HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = Spacing.s))

            val scrollState = rememberLazyListState()
            val contentModifier = Modifier.fillMaxWidth().weight(1f).testTag("day_notes_content")
            if (holidayName == null && payInfo == null && notes.isEmpty() && !notesLoading && !notesError) {
                Box(contentModifier, contentAlignment = Alignment.Center) {
                    Text(
                        text = "Nada para este día",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("day_empty_message")
                    )
                }
            } else LazyColumn(
                state = scrollState,
                userScrollEnabled = scrollEnabled,
                modifier = contentModifier,
                verticalArrangement = Arrangement.spacedBy(Spacing.s)
            ) {
                // Costa Rica Holidays trigger (sin BorderStroke: capta GPU por tarjeta).
                if (holidayName != null) {
                    item(key = "holiday", contentType = "notice") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = holidayColors.container),
                            shape = Radius.control,
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            // Una sola parada de TalkBack: "Feriado, Navidad".
                            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.testTag("holiday_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(Spacing.m),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.symbol_star),
                                    contentDescription = "Feriado",
                                    tint = holidayColors.icon,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(Spacing.s))
                                Text(
                                    text = holidayName,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = holidayColors.content,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                if (payInfo != null) {
                    item(key = "pay", contentType = "notice") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = payColors.container),
                            shape = Radius.control,
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {}
                                .testTag("pay_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(Spacing.m),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.symbol_payments),
                                    contentDescription = "Pago de salario",
                                    tint = payColors.icon,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(Spacing.s))
                                Text(
                                    text = payInfo,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = payColors.content,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                dayNotesItems(notes, notesLoading, notesError, onRetryNotes, onEditNote)
            }
        }
    }
}

/**
 * Botón + del día: abre un menú para elegir apunte o guardia. Si el día ya tiene guardia,
 * su sol o luna aparece a la derecha de «Guardia».
 */
@Composable
private fun AddDayEntryButton(onAdd: (DayEntryKind) -> Unit, currentGuard: GuardShift? = null) {
    val appearance = LocalCalendarAppearance.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilledTonalButton(
            onClick = { expanded = true },
            shape = Radius.control,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = appearance.add,
                contentColor = appearance.onAdd
            ),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(width = 48.dp, height = 30.dp)
                .testTag("add_day_note")
        ) {
            Icon(
                painter = painterResource(R.drawable.symbol_add),
                contentDescription = "Agregar apunte o guardia",
                modifier = Modifier.size(24.dp)
            )
        }
        // Menú propio en lugar de DropdownMenu: siempre se abre arriba del botón,
        // alineado a su borde derecho, aunque abajo haya espacio.
        if (expanded) Popup(
            popupPositionProvider = remember { AboveAnchorPositionProvider() },
            onDismissRequest = { expanded = false },
            properties = PopupProperties(focusable = true)
        ) {
            fun pick(kind: DayEntryKind) { expanded = false; onAdd(kind) }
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
                    // En temas oscuros la sombra no se ve y el menú tiene el mismo tono que el
                    // panel: sin borde se funde con él (negro sobre negro en OLED).
                    border = if (appearance.isDark || appearance.flatSurfaces)
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                    modifier = Modifier.semantics { paneTitle = "Agregar al día" }.testTag("add_entry_menu")
                ) {
                    Column(Modifier.width(IntrinsicSize.Max).padding(vertical = 8.dp)) {
                        // Un apunte puede llevar recordar desde su editor; la guardia tiene su selector.
                        DropdownMenuItem(
                            text = { Text("Apunte") },
                            leadingIcon = { Icon(painterResource(R.drawable.symbol_edit), contentDescription = null, modifier = Modifier.size(20.dp)) },
                            onClick = { pick(DayEntryKind.NOTE) },
                            modifier = Modifier.testTag("add_entry_note")
                        )
                        DropdownMenuItem(
                            // Siempre «Guardia», como «Apunte»; si el día ya tiene una, su figura
                            // a la derecha lo dice sin cambiar la palabra.
                            text = { Text("Guardia") },
                            leadingIcon = { Icon(painterResource(R.drawable.symbol_shield), contentDescription = null, modifier = Modifier.size(20.dp)) },
                            trailingIcon = currentGuard?.let { guard -> {
                                Canvas(Modifier.size(16.dp).testTag("add_entry_current_guard")) {
                                    drawGuardSymbol(guard, entryGlyphColor(guard, false, appearance.isDark))
                                }
                            } },
                            onClick = { pick(DayEntryKind.GUARD) },
                            modifier = Modifier.testTag("add_entry_guard").semantics {
                                if (currentGuard != null) stateDescription = "Ya tiene ${currentGuard.label.lowercase()}"
                            }
                        )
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
