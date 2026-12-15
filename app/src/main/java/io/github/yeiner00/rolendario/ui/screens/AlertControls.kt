package io.github.yeiner00.rolendario.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.entity.Alert
import io.github.yeiner00.rolendario.data.entity.encoded
import io.github.yeiner00.rolendario.notifications.DayNoteReminders
import io.github.yeiner00.rolendario.ui.theme.Spacing
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal data class AlertSelection(val date: LocalDate, val rules: List<Alert>) {
    val encoded get() = rules.encoded().orEmpty()
}

@Composable
internal fun EntryDate(date: LocalDate, enabled: Boolean, change: (LocalDate) -> Unit) {
    val context = LocalContext.current
    var dialog by remember(context) { mutableStateOf<DatePickerDialog?>(null) }
    DisposableEffect(context) { onDispose { dialog?.dismiss() } }
    Text(date.format(appDateFormat(stringResource(R.string.date_short_pattern))),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.testTag("note_date").clickable(enabled, onClickLabel = stringResource(R.string.alert_move)) {
            dialog = DatePickerDialog(context, { _, y, m, d -> change(LocalDate.of(y, m + 1, d)) },
                date.year, date.monthValue - 1, date.dayOfMonth).also { it.show() }
        }.padding(vertical = 6.dp))
}

@Composable
internal fun alertLabel(rule: Alert): String {
    val n = rule.offset
    return when (n) {
        0 -> stringResource(R.string.alert_today)
        1 -> stringResource(R.string.alert_yesterday)
        else -> pluralStringResource(R.plurals.alert_days, n, n)
    }
}

/** La hora del aviso se calcula al abrir el editor, nunca en cada celda del calendario. */
@Composable
private fun AlertCard(
    index: Int, rule: Alert, day: LocalDate?,
    busy: Boolean, edit: () -> Unit, remove: () -> Unit
) {
    val label = alertLabel(rule)
    val moment = rule.at(day ?: LocalDate.EPOCH, null)
    val hour = displayTime(moment.toLocalTime(), LocalUse24Hour.current)
    val detail = if (day == null) hour else {
        val date = moment.toLocalDate().format(appDateFormat(stringResource(R.string.date_short_pattern)))
        "$date · $hour"
    }
    val past = day != null && moment <= LocalDateTime.now()
    val text = if (past) "$detail · " + stringResource(R.string.alert_elapsed) else detail
    EntryOptionCard("alert_$index", label, text, busy, edit, remove) {
        Icon(painterResource(R.drawable.symbol_notifications), null, Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary)
    }
}

/** El catálogo usa días de antelación porque todavía no hay fecha para el registro. */
@Composable
internal fun AlertControls(
    rules: List<Alert>, busy: Boolean, pickTime: TimePicker?, day: LocalDate? = null,
    change: (List<Alert>) -> Unit
) {
    val context = LocalContext.current
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    var menu by remember(day) { mutableStateOf(false) }
    var template by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var error by remember(day) { mutableStateOf<Int?>(null) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    val clock = pickTime ?: rememberAppTimePicker(selectedDate)
    var calendar by remember(context) { mutableStateOf<DatePickerDialog?>(null) }
    DisposableEffect(context) { onDispose { calendar?.dismiss() } }

    fun chooseTime(days: Int, index: Int? = null) {
        menu = false
        template = false
        error = null
        val target = day?.minusDays(days.toLong())
        val now = LocalDateTime.now()
        if (target != null && target.atTime(23, 59) <= now) {
            error = R.string.note_error_future_time
            return
        }
        selectedDate = target
        val preferred = index?.let { rules[it].time } ?: LocalTime.of(if (days == 0) 8 else 19, 0)
        val initial = if (target == null || target.atTime(preferred) > now) preferred
            else minOf(now.plusHours(1), target.atTime(23, 59)).toLocalTime().withSecond(0).withNano(0)
        clock(initial) { time ->
            val rule = Alert(days, time)
            when {
                target != null && target.atTime(time) <= LocalDateTime.now() -> error = R.string.note_error_future_time
                rules.withIndex().any { it.index != index && it.value == rule } -> error = R.string.alert_duplicate
                else -> {
                    val next = rules.toMutableList()
                    if (index == null) next.add(rule) else next[index] = rule
                    change(next)
                }
            }
        }
    }

    fun chooseDate(index: Int? = null) {
        menu = false
        error = null
        if (day == null) {
            editing = index
            template = true
            return
        }
        val today = LocalDate.now()
        if (day < today) return
        val initial = day.minusDays(index?.let { rules[it].offset.toLong() } ?: 2L).coerceIn(today, day)
        val zone = ZoneId.systemDefault()
        calendar = DatePickerDialog(context, { _, year, month, date ->
            val picked = LocalDate.of(year, month + 1, date)
            if (picked in LocalDate.now()..day) chooseTime(ChronoUnit.DAYS.between(picked, day).toInt(), index)
            else error = R.string.note_error_future_time
        }, initial.year, initial.monthValue - 1, initial.dayOfMonth).also {
            it.datePicker.minDate = today.atStartOfDay(zone).toInstant().toEpochMilli()
            it.datePicker.maxDate = day.atStartOfDay(zone).toInstant().toEpochMilli()
            it.show()
        }
    }

    rules.forEachIndexed { index, rule ->
        AlertCard(index, rule, day, busy, edit = {
            focus.clearFocus()
            if (rule.offset > 1 || (day != null && day.minusDays(rule.offset.toLong()) < LocalDate.now()))
                chooseDate(index)
            else chooseTime(rule.offset, index)
        }, remove = {
            error = null
            change(rules.filterIndexed { i, _ -> i != index })
        })
    }
    Box {
        EntryOptionButton("add_alert", stringResource(if (rules.isEmpty()) R.string.note_remind else R.string.alert_add),
            busy, onClick = {
            focus.clearFocus()
            error = null
            if (day == LocalDate.now()) chooseTime(0) else menu = true
        }) {
            Icon(painterResource(if (rules.isEmpty()) R.drawable.symbol_notifications else R.drawable.symbol_add),
                null, Modifier.size(18.dp))
        }
        if (menu) DropdownMenu(expanded = true, onDismissRequest = { menu = false }) {
            val now = LocalDateTime.now()
            DropdownMenuItem(text = { Text(stringResource(R.string.alert_today)) },
                modifier = Modifier.testTag("preset_today"), onClick = { chooseTime(0) })
            if (day == null || day.minusDays(1).atTime(23, 59) > now) {
                DropdownMenuItem(text = { Text(stringResource(R.string.alert_yesterday)) },
                    modifier = Modifier.testTag("preset_day"), onClick = { chooseTime(1) })
            }
            if (day == null || day > now.toLocalDate().plusDays(1)) {
                DropdownMenuItem(text = { Text(stringResource(R.string.alert_custom)) },
                    modifier = Modifier.testTag("preset_custom"), onClick = { chooseDate() })
            }
        }
    }
    if (template) {
        var days by rememberSaveable { mutableStateOf(editing?.let { rules[it].offset.toString() } ?: "2") }
        val count = days.toIntOrNull()?.takeIf { it in 0..365 }
        NoteDialog(onDismissRequest = { template = false }, title = { Text(stringResource(R.string.alert_custom)) },
            text = {
                OutlinedTextField(days, { if (it.length <= 3 && it.all(Char::isDigit)) days = it },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text(stringResource(R.string.alert_days_label)) })
            }, confirmButton = {
                TextButton(enabled = count != null, onClick = { chooseTime(requireNotNull(count), editing) }) {
                    Text(stringResource(R.string.ok))
                }
            }, dismissButton = { TextButton(onClick = { template = false }) { Text(stringResource(R.string.cancel)) } })
    }
    error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("alert_error")) }
}

@Composable
internal fun rememberAlertSubmit(
    active: Boolean, valid: Boolean, error: (String) -> Unit, save: () -> Unit
): () -> Unit {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scheduler = remember(context) { DayNoteReminders(context) }
    fun submit() {
        if (active && !scheduler.notificationsEnabled()) error(resources.getString(R.string.note_error_notifications_off))
        else save()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) submit() else error(resources.getString(R.string.note_error_permission_denied))
    }
    return {
        if (!valid) error(resources.getString(R.string.note_error_future_time))
        else if (active && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else submit()
    }
}
