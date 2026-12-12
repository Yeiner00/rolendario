package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.yeiner00.rolendario.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.repository.DayNoteRepository
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.ui.viewmodel.NoteSaveState
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Registrar una marca en un día, o cambiar o eliminar la que ya tiene. Lleva un detalle corto
 * opcional ("Primeros auxilios") y el horario, que empieza con el de la marca (o el ya
 * registrado) y se puede cambiar o quitar antes de guardar; queda guardado en el registro
 * aunque después cambie el de la marca.
 */
@Composable
internal fun MarkEntryDialog(
    date: LocalDate,
    markId: String,
    /** La marca en el catálogo; null si fue eliminada (solo se puede borrar el registro). */
    mark: Mark?,
    /** El registro del día, si ya lo tiene. */
    existing: DayNote?,
    state: NoteSaveState,
    /** El horario (null: sin horario) y el detalle, que puede ir vacío. */
    onSave: (GuardHours?, String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    pickTime: TimePicker = rememberAppTimePicker()
) {
    val busy = state == NoteSaveState.Saving
    val colors = MaterialTheme.colorScheme
    val initial = if (existing != null) existing.markHoursText else mark?.hours
    var withHours by rememberSaveable(markId, existing?.id) { mutableStateOf(initial != null) }
    var hoursText by rememberSaveable(markId, existing?.id) {
        mutableStateOf(initial ?: mark?.hours ?: DEFAULT_HOURS)
    }
    var detail by rememberSaveable(markId, existing?.id) { mutableStateOf(existing?.text.orEmpty()) }
    val hours = GuardHours.parse(hoursText) ?: GuardHours.parse(DEFAULT_HOURS)!!
    val problem = if (withHours && hours.start == hours.end) stringResource(R.string.mark_problem_same_hours) else null
    val name = mark?.name ?: LocalMarkCatalog.current.deletedName
    NoteDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                verticalAlignment = Alignment.CenterVertically) {
                MarkBadge(mark, size = 24.dp)
                Text(name, Modifier.weight(1f, fill = false))
                Text(date.format(appDateFormat(stringResource(R.string.date_short_pattern))), style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant.copy(alpha = 0.6f))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                if (mark == null) {
                    Text(stringResource(R.string.mark_entry_gone),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    existing?.markDetail?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    displayHours(existing?.markHoursText, LocalUse24Hour.current)?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                } else {
                    // Sin foco al abrir: registrar una guardia sigue siendo abrir y guardar.
                    OutlinedTextField(
                        value = detail,
                        onValueChange = { if (it.length <= DayNoteRepository.MAX_MARK_DETAIL_LENGTH) detail = it.replace('\n', ' ') },
                        label = { Text(stringResource(R.string.mark_entry_detail)) },
                        singleLine = true, enabled = !busy,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth().testTag("mark_entry_detail")
                    )
                    val withHoursDescription = stringResource(R.string.a11y_with_hours)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.mark_hours), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Switch(checked = withHours, onCheckedChange = { withHours = it }, enabled = !busy,
                            modifier = Modifier.testTag("mark_entry_hours_switch").semantics { contentDescription = withHoursDescription })
                    }
                    if (withHours) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            TimeButton(hours.start, "mark_entry_start") { pickTime(hours.start) { hoursText = hours.copy(start = it).text } }
                            Text("–", color = colors.onSurfaceVariant)
                            TimeButton(hours.end, "mark_entry_end") { pickTime(hours.end) { hoursText = hours.copy(end = it).text } }
                        }
                        // 13:00–00:00 o 22:00–06:00: el fin cae al día siguiente.
                        if (problem == null && hours.end <= hours.start) {
                            Text(stringResource(R.string.mark_ends_next_day), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                    }
                    if (problem != null) {
                        Text(problem, color = colors.error, style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("mark_entry_problem"))
                    }
                }
                (state as? NoteSaveState.Error)?.let {
                    Text(it.message.resolve(LocalResources.current), color = colors.error, modifier = Modifier.testTag("mark_entry_error"))
                }
            }
        },
        leadingAction = if (existing == null) null else { {
            TextButton(onClick = onDelete, enabled = !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                modifier = Modifier.testTag("mark_entry_delete")) { Text(stringResource(R.string.delete)) }
        } },
        confirmButton = {
            if (mark != null) TextButton(onClick = { onSave(if (withHours) hours else null, detail.trim()) },
                enabled = !busy && problem == null, modifier = Modifier.testTag("mark_entry_save")) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

// Punto de partida al activar el horario en una marca que no tiene uno.
private val DEFAULT_HOURS = GuardHours(LocalTime.of(8, 0), LocalTime.of(16, 0)).text
