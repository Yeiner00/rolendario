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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.repository.DayNoteRepository
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.ui.viewmodel.NoteSaveState
import java.time.LocalDate
import java.time.LocalDateTime
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.remember
import io.github.yeiner00.rolendario.data.entity.Alert
import io.github.yeiner00.rolendario.data.entity.encoded
import io.github.yeiner00.rolendario.data.entity.fixedTimes
import io.github.yeiner00.rolendario.data.entity.rules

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
    onSave: (GuardHours?, String, AlertSelection) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    pickTime: TimePicker? = null
) {
    val busy = state == NoteSaveState.Saving
    val colors = MaterialTheme.colorScheme
    val initial = if (existing != null) existing.markHoursText else mark?.hours
    var hoursText by rememberSaveable(markId, existing?.id) { mutableStateOf(initial) }
    val hours = remember(hoursText) { GuardHours.parse(hoursText) }
    var detail by rememberSaveable(markId, existing?.id) { mutableStateOf(existing?.text.orEmpty()) }
    var day by rememberSaveable(date, markId) { mutableStateOf(date) }
    var error by rememberSaveable(date, markId) { mutableStateOf<String?>(null) }
    val initialRules = remember(existing, mark, date) {
        val start = GuardHours.parse(initial)?.start
        if (existing != null) existing.rules().fixedTimes(start)
        else {
            val now = LocalDateTime.now()
            Alert.decode(mark?.defaultAlerts).fixedTimes(start).filter { it.at(date, null) > now }
        }
    }
    var raw by rememberSaveable(date, markId, existing?.id) { mutableStateOf(initialRules.encoded()) }
    val rules = remember(raw) { Alert.decode(raw) }
    val preserve = existing != null && day == date && initialRules == rules
    val selected = if (day < LocalDate.now() && !preserve) emptyList() else rules
    val active = selected.any { it.at(day, null) > LocalDateTime.now() }
    val submit = rememberAlertSubmit(active, selected.isEmpty() || preserve || active, { error = it }) {
        onSave(hours, detail.trim(), AlertSelection(day, selected))
    }
    val invalidHours = hours != null && hours.start == hours.end
    val name = mark?.name ?: LocalMarkCatalog.current.deletedName
    NoteDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                verticalAlignment = Alignment.CenterVertically) {
                MarkBadge(mark, size = 24.dp)
                Text(name, Modifier.weight(1f, fill = false))
                EntryDate(day, !busy && mark != null) { day = it; error = null }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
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
                    MarkHoursControl(hours, busy, pickTime) { hoursText = it?.text }
                    if (invalidHours) Text(stringResource(R.string.mark_problem_same_hours), color = colors.error)
                    if (day >= LocalDate.now()) AlertControls(rules, busy, pickTime, day) {
                        raw = it.encoded()
                        error = null
                    }
                    error?.let { Text(it, color = colors.error) }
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
            if (mark != null) TextButton(onClick = submit,
                enabled = !busy && !invalidHours, modifier = Modifier.testTag("mark_entry_save")) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
