package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.entity.GuardHours
import java.time.LocalTime

@Composable
internal fun EntryOptionButton(
    tag: String, label: String, busy: Boolean, onClick: () -> Unit, icon: @Composable () -> Unit
) {
    TextButton(enabled = !busy, onClick = onClick, modifier = Modifier.testTag(tag)) {
        icon()
        Text(label, Modifier.padding(start = 6.dp))
    }
}

@Composable
internal fun EntryOptionCard(
    tag: String, label: String, detail: String, busy: Boolean, edit: () -> Unit, remove: () -> Unit,
    hint: String? = null, icon: @Composable () -> Unit
) {
    DayEntryCard(Modifier.testTag(tag)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).testTag("edit_$tag")
                .clickable(enabled = !busy, role = Role.Button, onClick = edit).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                icon()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                    Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (hint != null) Text(hint, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(enabled = !busy, onClick = remove, modifier = Modifier.testTag("remove_$tag")) {
                Icon(painterResource(R.drawable.symbol_close), stringResource(R.string.alert_remove, "$label $detail"),
                    Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ClockIcon() {
    val tint = LocalContentColor.current
    Canvas(Modifier.size(18.dp)) {
        with(requireNotNull(MarkIcons["clock"])) { draw(tint, Offset.Zero, size) }
    }
}

/** Solo se modifica el horario del formulario al confirmar el segundo reloj. */
@Composable
internal fun MarkHoursControl(
    hours: GuardHours?, busy: Boolean, pickTime: TimePicker?, change: (GuardHours?) -> Unit
) {
    val focus = LocalFocusManager.current
    var pendingStart by remember { mutableStateOf<LocalTime?>(null) }
    val startPicker = pickTime ?: rememberAppTimePicker(titleRes = R.string.hours_start)
    val endPicker = pickTime ?: rememberAppTimePicker(titleRes = R.string.hours_end, differentFrom = pendingStart)
    fun choose() {
        focus.clearFocus()
        startPicker(hours?.start ?: LocalTime.of(8, 0)) { start ->
            pendingStart = start
            val end = hours?.end ?: start.plusHours(8)
            endPicker(end) { finish ->
                if (start != finish) change(GuardHours(start, finish))
            }
        }
    }
    val label = stringResource(R.string.mark_hours)
    if (hours == null) {
        EntryOptionButton("add_hours", label, busy, ::choose) { ClockIcon() }
    } else {
        val use24 = LocalUse24Hour.current
        val detail = displayTime(hours.start, use24) + " – " + displayTime(hours.end, use24)
        val hint = if (hours.end < hours.start) stringResource(R.string.mark_ends_next_day) else null
        EntryOptionCard("hours", label, detail, busy, ::choose, { change(null) }, hint) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) { ClockIcon() }
        }
    }
}
