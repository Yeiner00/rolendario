package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.background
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
import java.time.LocalDate

@Composable
internal fun DayDetailPanel(
    selectedDate: LocalDate,
    config: ShiftConfig,
    modifier: Modifier = Modifier,
    scrollEnabled: Boolean = true,
    notes: List<DayNote> = emptyList(),
    notesLoading: Boolean = false,
    notesError: Boolean = false,
    onAddNote: () -> Unit = {},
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
    // "Lunes 30 nov · En 20 días": fecha corta y, en gris, su distancia a hoy.
    val relativeColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
    val relativeSize = MaterialTheme.typography.labelLarge.fontSize
    val formattedDate = remember(selectedDate, today, relativeColor, relativeSize) {
        buildAnnotatedString {
            append(shortDayLabel(selectedDate, (today ?: LocalDate.now()).year))
            if (today != null) {
                withStyle(SpanStyle(color = relativeColor, fontSize = relativeSize, fontWeight = FontWeight.Normal)) {
                    append("  ·  ")
                    append(relativeDayLabel(selectedDate, today) ?: "Hoy")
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
                FilledTonalButton(
                    onClick = onAddNote,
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
                        contentDescription = "Agregar nota o recordatorio",
                        modifier = Modifier.size(24.dp)
                    )
                }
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
                            modifier = Modifier.fillMaxWidth().testTag("holiday_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(Spacing.m),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.symbol_star),
                                    contentDescription = "Feriado Oficial CR",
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
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                            shape = Radius.control,
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pay_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(Spacing.m),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.symbol_payments),
                                    contentDescription = "Pago de salario",
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(Spacing.s))
                                Text(
                                    text = payInfo,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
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
