package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.entity.ShiftConfig
import com.example.utils.CRHolidayConfig
import com.example.utils.PayDayConfig
import com.example.data.entity.DayNote
import com.example.ui.theme.DayNotePalette
import java.time.LocalDate
import java.time.format.TextStyle

@Composable
internal fun DayDetailPanel(
    selectedDate: LocalDate,
    config: ShiftConfig,
    modifier: Modifier = Modifier.height(320.dp),
    scrollEnabled: Boolean = true,
    notes: List<DayNote> = emptyList(),
    notesLoading: Boolean = false,
    notesError: Boolean = false,
    onAddNote: () -> Unit = {},
    onEditNote: (DayNote) -> Unit = {},
    onRetryNotes: () -> Unit = {}
) {
    val dayOfWeekName = remember(selectedDate) {
        selectedDate.dayOfWeek.getDisplayName(TextStyle.FULL, localeCR)
            .replaceFirstChar { it.titlecase() }
    }
    val formattedFullDate = remember(selectedDate, dayOfWeekName) {
        "$dayOfWeekName, ${selectedDate.dayOfMonth} de ${
            selectedDate.month.getDisplayName(TextStyle.FULL, localeCR)
        } ${selectedDate.year}"
    }

    val holidayName = remember(selectedDate) { CRHolidayConfig.getHolidayForDate(selectedDate) }
    val payInfo = remember(selectedDate) { PayDayConfig.getPayInfo(selectedDate) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("day_detail_panel")
            .padding(horizontal = 8.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formattedFullDate,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))

            val scrollState = rememberScrollState()
            val scrollMod = if (scrollEnabled) Modifier.verticalScroll(scrollState) else Modifier
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .then(scrollMod),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalButton(onClick = onAddNote,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(DayNotePalette.AccentArgb),
                        contentColor = Color(DayNotePalette.OnAccentArgb)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("add_day_note")) {
                    Text("+", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(8.dp))
                    Text("Agregar")
                }
                DayNotesList(notes, notesLoading, notesError, onRetryNotes, onEditNote)

                // Costa Rica Holidays trigger (sin BorderStroke: capta GPU por tarjeta).
                if (holidayName != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(8.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.symbol_star),
                                contentDescription = "Feriado Oficial CR",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Feriado Oficial de Costa Rica",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = holidayName,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
                if (payInfo != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        shape = RoundedCornerShape(8.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pay_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.symbol_payments),
                                contentDescription = "Pago de salario",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Pago de salario",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = payInfo,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
