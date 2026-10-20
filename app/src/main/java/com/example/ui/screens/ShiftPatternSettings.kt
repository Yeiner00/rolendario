package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.entity.ReferenceType
import java.time.LocalDate

@Composable
internal fun ShiftPatternSettings(
    draft: SettingsDraft,
    onDraftChange: (SettingsDraft) -> Unit,
    patternSaving: Boolean,
    onSave: () -> Unit
) {
    val context = LocalContext.current
    val workDaysInput = draft.workDays
    val freeDaysInput = draft.freeDays
    val referenceDateInput = draft.referenceDate
    val referenceTypeInput = draft.referenceType
    val workError = remember(workDaysInput) { validateDayCount(workDaysInput, "Días trabajados") }
    val freeError = remember(freeDaysInput) { validateDayCount(freeDaysInput, "Días libres") }
    val dateError = remember(referenceDateInput) { validateReferenceDate(referenceDateInput) }

    Card(
        modifier = Modifier.fillMaxWidth().testTag("config_rol_card"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.symbol_calendar_month), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Racha de Ciclo de Turnos", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = workDaysInput,
                    onValueChange = { onDraftChange(draft.copy(workDays = it)) },
                    enabled = !patternSaving,
                    label = { Text("Días Trabajados") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("work_days_input"),
                    singleLine = true,
                    isError = workError != null,
                    supportingText = { if (workError != null) Text(workError, modifier = Modifier.testTag("work_days_error").semantics { liveRegion = LiveRegionMode.Polite }) }
                )
                OutlinedTextField(
                    value = freeDaysInput,
                    onValueChange = { onDraftChange(draft.copy(freeDays = it)) },
                    enabled = !patternSaving,
                    label = { Text("Días Libres") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("free_days_input"),
                    singleLine = true,
                    isError = freeError != null,
                    supportingText = { if (freeError != null) Text(freeError, modifier = Modifier.testTag("free_days_error").semantics { liveRegion = LiveRegionMode.Polite }) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Reference anchor Datepicker
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp))
                    .testTag("reference_date_picker")
                    .clickable(enabled = !patternSaving) {
                        val parsed = try {
                            LocalDate.parse(referenceDateInput)
                        } catch (e: Exception) {
                            LocalDate.now()
                        }
                        val dpd = DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                onDraftChange(draft.copy(referenceDate = LocalDate.of(year, month + 1, day).toString()))
                            },
                            parsed.year,
                            parsed.monthValue - 1,
                            parsed.dayOfMonth
                        )
                        dpd.show()
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Fecha de Referencia (Anclaje)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = referenceDateInput,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(painterResource(R.drawable.symbol_edit), contentDescription = "Elegir Fecha Anclaje")
            }

            if (dateError != null) {
                Text(
                    text = dateError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp).testTag("reference_date_error").semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Reference type segment
            Text(
                text = "En la fecha de referencia, mi rol inicia en:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !patternSaving, role = Role.RadioButton) { onDraftChange(draft.copy(referenceType = ReferenceType.WORK)) }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .sizeIn(minHeight = 48.dp)
                ) {
                    RadioButton(selected = referenceTypeInput == ReferenceType.WORK, onClick = { onDraftChange(draft.copy(referenceType = ReferenceType.WORK)) }, enabled = !patternSaving)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Días Trabajados", style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !patternSaving, role = Role.RadioButton) { onDraftChange(draft.copy(referenceType = ReferenceType.FREE)) }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .sizeIn(minHeight = 48.dp)
                ) {
                    RadioButton(selected = referenceTypeInput == ReferenceType.FREE, onClick = { onDraftChange(draft.copy(referenceType = ReferenceType.FREE)) }, enabled = !patternSaving)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Días Libres", style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Save Button
            Button(
                onClick = onSave,
                enabled = !patternSaving && listOf(workError, freeError, dateError).all { it == null },
                modifier = Modifier.fillMaxWidth().testTag("save_pattern_button"),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(if (patternSaving) "Guardando…" else "Guardar Cambios de Rol")
            }
        }
    }
}
