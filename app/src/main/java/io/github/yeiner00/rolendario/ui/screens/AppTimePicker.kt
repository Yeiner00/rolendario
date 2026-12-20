package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.res.stringResource
import io.github.yeiner00.rolendario.R
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker as MaterialTimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.TimePickerDisplayMode
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.ui.anim.DialogFade
import io.github.yeiner00.rolendario.ui.theme.popupBorder
import io.github.yeiner00.rolendario.ui.theme.popupContainerColor
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import io.github.yeiner00.rolendario.data.entity.GuardHours

/** Abre un selector de hora con [current] y entrega la hora elegida solo si se confirma. */
internal typealias TimePicker = (current: LocalTime, onPicked: (LocalTime) -> Unit) -> Unit

/**
 * Selector de hora de Material 3, con los colores y la animación de los demás
 * diálogos de la app. Entrega la hora solo si se confirma.
 */
@Composable
internal fun rememberAppTimePicker(
    alertDate: LocalDate? = null, titleRes: Int? = null, differentFrom: LocalTime? = null
): TimePicker {
    var request by remember { mutableStateOf<TimeRequest?>(null) }
    request?.let { current ->
        AppTimePickerDialog(
            initial = current.initial, alertDate = alertDate, titleRes = titleRes, differentFrom = differentFrom,
            onDismiss = { request = null },
            onConfirm = { picked -> request = null; current.onPicked(picked) }
        )
    }
    return remember { { initial, onPicked -> request = TimeRequest(initial, onPicked) } }
}

private class TimeRequest(val initial: LocalTime, val onPicked: (LocalTime) -> Unit)

@Composable
private fun AppTimePickerDialog(
    initial: LocalTime, alertDate: LocalDate?, titleRes: Int?, differentFrom: LocalTime?,
    onDismiss: () -> Unit, onConfirm: (LocalTime) -> Unit
) {
    val use24 = LocalUse24Hour.current
    val state = key(use24) {
        rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = use24)
    }
    // Reloj por defecto; el botón alterna con el teclado, como el selector del sistema.
    var mode by remember { mutableStateOf(TimePickerDisplayMode.Picker) }
    val invalid = when {
        alertDate != null && alertDate.atTime(state.hour, state.minute) <= LocalDateTime.now() -> R.string.note_error_future_time
        differentFrom != null && differentFrom.hour == state.hour && differentFrom.minute == state.minute -> R.string.mark_problem_same_hours
        else -> null
    }
    TimePickerDialog(
        onDismissRequest = onDismiss,
        // Título propio, con los textos de la app.
        title = {
            Text(stringResource(when {
                invalid != null -> invalid
                titleRes != null -> titleRes
                mode == TimePickerDisplayMode.Picker -> R.string.time_picker_select
                else -> R.string.time_picker_type
            }), color = if (invalid != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 20.dp))
        },
        confirmButton = {
            TextButton(enabled = invalid == null, onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) },
                modifier = Modifier.testTag("time_picker_confirm")) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("time_picker_cancel")) { Text(stringResource(R.string.cancel)) }
        },
        modeToggleButton = {
            TimePickerDialogDefaults.DisplayModeToggle(
                onDisplayModeChange = {
                    mode = if (mode == TimePickerDisplayMode.Picker) TimePickerDisplayMode.Input else TimePickerDisplayMode.Picker
                },
                displayMode = mode
            )
        },
        containerColor = popupContainerColor(),
        modifier = Modifier.popupBorder(popupBorder(), TimePickerDialogDefaults.shape)
    ) {
        DialogFade()
        if (mode == TimePickerDisplayMode.Picker) MaterialTimePicker(state = state) else TimeInput(state = state)
    }
}

// Solo presentación. Room y los borradores conservan siempre las horas en formato de 24 h.
internal val LocalUse24Hour = compositionLocalOf { true }

internal fun displayTime(time: LocalTime, use24: Boolean): String =
    time.format(appDateFormat(if (use24) "HH:mm" else "h:mm a"))

/**
 * "07:00–19:00" o "7 a.m. – 7:30 p.m.": con a.m./p.m. el guion lleva espacios, porque pegado al
 * punto y al número se perdía, y las horas en punto van sin ":00", que solo ocupaba sitio.
 * Si no cabe en una línea, se parte entre las dos horas.
 */
internal fun displayHours(hours: String?, use24: Boolean): String? {
    if (use24 || hours == null) return hours
    val range = GuardHours.parse(hours) ?: return hours
    return listOf(range.start, range.end).joinToString("\u00A0– ") {
        it.format(appDateFormat(if (it.minute == 0) "h a" else "h:mm a")).replace(' ', '\u00A0')
    }
}
