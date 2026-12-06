package io.github.yeiner00.rolendario.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.GuardSchedule
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.ui.theme.Spacing
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Abre un selector de hora con [current] y entrega la hora elegida solo si se confirma. */
internal typealias TimePicker = (current: LocalTime, onPicked: (LocalTime) -> Unit) -> Unit

/**
 * Horario de las guardias nuevas de día y de noche. Las ya registradas conservan el suyo.
 * No deja guardar horarios que se solapen; tocarse en un extremo sí se permite.
 */
@Composable
internal fun GuardSettingsDialog(
    initial: GuardSchedule,
    onSave: (GuardSchedule) -> Unit,
    onDismiss: () -> Unit,
    pickTime: TimePicker = systemTimePicker()
) {
    var dayText by rememberSaveable { mutableStateOf(initial.day.text) }
    var nightText by rememberSaveable { mutableStateOf(initial.night.text) }
    val draft = GuardSchedule(
        day = GuardHours.parse(dayText) ?: initial.day,
        night = GuardHours.parse(nightText) ?: initial.night
    )
    val problem = draft.problem
    val colors = MaterialTheme.colorScheme
    NoteDialog(
        onDismissRequest = onDismiss,
        title = { Text("Guardia") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                GuardShift.entries.forEach { shift ->
                    val hours = draft.hours(shift)
                    fun update(next: GuardHours) {
                        if (shift == GuardShift.DAY) dayText = next.text else nightText = next.text
                    }
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        GuardBadge(shift, size = 24.dp)
                        Text(if (shift == GuardShift.DAY) "Día" else "Noche",
                            style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        val key = shift.name.lowercase()
                        TimeButton(hours.start, "guard_${key}_start") { pickTime(hours.start) { update(hours.copy(start = it)) } }
                        Text("–", color = colors.onSurfaceVariant)
                        TimeButton(hours.end, "guard_${key}_end") { pickTime(hours.end) { update(hours.copy(end = it)) } }
                    }
                }
                Text("Se aplica a las guardias nuevas; las ya registradas conservan su horario.",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                if (problem != null) {
                    Text(problem, color = colors.error, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("guard_settings_error"))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }, enabled = problem == null && draft != initial,
                modifier = Modifier.testTag("guard_settings_save")) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun TimeButton(time: LocalTime, tag: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.testTag(tag),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) {
        Text(time.format(HourFormat))
    }
}

private val HourFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun systemTimePicker(): TimePicker {
    val context = LocalContext.current
    return remember(context) {
        { current, onPicked ->
            TimePickerDialog(context, { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) },
                current.hour, current.minute, true).show()
        }
    }
}
