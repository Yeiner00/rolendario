package io.github.yeiner00.rolendario.ui.screens

import androidx.annotation.StringRes
import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.ui.anim.DialogFade
import io.github.yeiner00.rolendario.ui.anim.applyDialogFade
import io.github.yeiner00.rolendario.ui.anim.rememberReducedMotion
import io.github.yeiner00.rolendario.ui.theme.Radius
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.ui.theme.popupBorder
import io.github.yeiner00.rolendario.ui.theme.popupContainerColor
import io.github.yeiner00.rolendario.utils.HolidayCalendar
import io.github.yeiner00.rolendario.utils.MyPayKind
import io.github.yeiner00.rolendario.utils.MyPayRule
import io.github.yeiner00.rolendario.utils.PayCalendar
import io.github.yeiner00.rolendario.utils.PayDayConfig
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

/**
 * Los pagos que pinta el calendario. Fuera de MainScreen (vistas sueltas y pruebas) son los del
 * Gobierno de Costa Rica, los de siempre.
 */
val LocalPays = staticCompositionLocalOf { PayCalendar.GOVERNMENT_ONLY }

/**
 * Más opciones → Pagos: cuándo cobra la persona, una sola opción. Las fechas del Gobierno (solo con
 * los feriados de Costa Rica) o una regla sencilla con la que la app calcula todas las fechas.
 * Debajo, los próximos pagos de ejemplo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaysDialog(
    /** Con los feriados de Costa Rica se ofrecen las fechas del Gobierno. */
    governmentAvailable: Boolean,
    rule: MyPayRule,
    holidays: HolidayCalendar,
    today: LocalDate,
    /** El año que se está viendo: si es posterior a los incluidos, la pantalla lo avisa. */
    visibleYear: Int,
    onSave: (rule: MyPayRule) -> Unit,
    onDismiss: () -> Unit
) {
    var kind by rememberSaveable { mutableStateOf(rule.kind) }
    var day by rememberSaveable { mutableIntStateOf(rule.day) }
    // La fecha de un pago se pide solo para "cada dos semanas"; de entrada, el viernes más reciente.
    var anchor by rememberSaveable {
        mutableStateOf((rule.anchor ?: today.with(TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY))).toString())
    }
    var weekday by rememberSaveable { mutableStateOf(rule.weekday) }
    var moveToWorkday by rememberSaveable { mutableStateOf(rule.moveToWorkday) }
    val draft = MyPayRule(kind, day, LocalDate.parse(anchor), weekday, moveToWorkday)
    val upcoming = remember(draft, holidays, today) { PayCalendar(draft, holidays).nextPays(today, 3) }
    val options = MyPayKind.entries.filter { it != MyPayKind.GOVERNMENT || governmentAvailable }

    val context = LocalContext.current
    val resources = LocalResources.current
    val longDate = appDateFormat(stringResource(R.string.date_long_pattern))
    val reducedMotion = rememberReducedMotion()
    var picker by remember(context) { mutableStateOf<DatePickerDialog?>(null) }
    DisposableEffect(context) { onDispose { picker?.dismiss() } }

    AlertDialog(
        containerColor = popupContainerColor(),
        onDismissRequest = onDismiss,
        title = { DialogFade(); Text(stringResource(R.string.menu_pays)) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).testTag("pays_content"),
                verticalArrangement = Arrangement.spacedBy(Spacing.s)
            ) {
                Text(
                    stringResource(R.string.pays_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    options.forEach { option ->
                        KindRow(option, selected = option == kind, onClick = { kind = option })
                        if (option == kind) when (option) {
                            MyPayKind.GOVERNMENT -> Column(
                                Modifier.padding(start = OPTION_INDENT),
                                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                            ) {
                                Text(stringResource(R.string.pays_government_years, governmentYears(resources)),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("government_years"))
                                // Cada año se agregan en una actualización; hasta entonces el calendario no los marca.
                                if (visibleYear > PayDayConfig.years.last()) {
                                    Text(
                                        stringResource(R.string.pays_government_missing_year, visibleYear),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.testTag("government_missing_year")
                                    )
                                }
                            }
                            MyPayKind.MONTHLY -> DayStepper(day, onChange = { day = it })
                            MyPayKind.BIWEEKLY -> Column(Modifier.padding(start = OPTION_INDENT)) {
                                Text(stringResource(R.string.pays_biweekly_anchor), style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OutlinedButton(
                                    onClick = {
                                        picker?.dismiss()
                                        val shown = LocalDate.parse(anchor)
                                        picker = DatePickerDialog(context, { _, year, month, dayOfMonth ->
                                            anchor = LocalDate.of(year, month + 1, dayOfMonth).toString()
                                        }, shown.year, shown.monthValue - 1, shown.dayOfMonth).also {
                                            it.window?.applyDialogFade(reducedMotion)
                                            it.show()
                                        }
                                    },
                                    modifier = Modifier.testTag("my_pay_anchor")
                                ) { Text(LocalDate.parse(anchor).format(longDate).replaceFirstChar { it.uppercase() }) }
                            }
                            MyPayKind.WEEKLY -> FlowRow(
                                Modifier.padding(start = OPTION_INDENT),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                            ) {
                                WEEK.forEach { option ->
                                    FilterChip(
                                        selected = option == weekday,
                                        onClick = { weekday = option },
                                        label = { Text(option.getDisplayName(TextStyle.SHORT, appLocale).replace(".", "")
                                            .replaceFirstChar { it.titlecase(appLocale) }) },
                                        modifier = Modifier.testTag("my_pay_weekday_${option.value}")
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                }
                // Las fechas del Gobierno ya vienen ajustadas; el adelanto es para las calculadas.
                if (draft.isCalculated) {
                    Row(
                        Modifier.fillMaxWidth().clip(Radius.control)
                            .toggleable(value = moveToWorkday, role = Role.Checkbox, onValueChange = { moveToWorkday = it })
                            .testTag("my_pay_move").padding(vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s)
                    ) {
                        Checkbox(checked = moveToWorkday, onCheckedChange = null)
                        Text(stringResource(R.string.pays_move_to_workday),
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
                if (upcoming.isNotEmpty()) {
                    Text(
                        stringResource(R.string.pays_upcoming, upcoming.joinToString(", ") { shortDate(resources, it) }),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("my_pay_upcoming")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(when (kind) {
                        MyPayKind.NONE -> MyPayRule.NONE
                        MyPayKind.GOVERNMENT -> MyPayRule.GOVERNMENT
                        else -> draft
                    })
                },
                modifier = Modifier.testTag("save_pays")
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("close_pays")) { Text(stringResource(R.string.cancel)) } },
        modifier = Modifier.popupBorder(popupBorder(), AlertDialogDefaults.shape).testTag("pays_dialog")
            .semantics { testTagsAsResourceId = true }
    )
}

@Composable
private fun KindRow(kind: MyPayKind, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(Radius.control)
            .background(if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .testTag("my_pay_kind_${kind.name}").padding(horizontal = Spacing.s, vertical = Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f)) {
            Text(stringResource(kind.title()), style = MaterialTheme.typography.bodyMedium)
            kind.hint()?.let {
                Text(stringResource(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** El día del mes, del 1 al 31; si el mes es más corto, se cobra el último. */
@Composable
private fun DayStepper(day: Int, onChange: (Int) -> Unit) {
    Column(Modifier.padding(start = OPTION_INDENT)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            FilledTonalIconButton(onClick = { onChange(day - 1) }, enabled = day > 1, modifier = Modifier.testTag("my_pay_day_minus")) {
                Icon(painterResource(R.drawable.symbol_remove), contentDescription = stringResource(R.string.a11y_day_before), modifier = Modifier.size(20.dp))
            }
            Text(stringResource(R.string.pays_day_of_month, day), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("my_pay_day"))
            FilledTonalIconButton(onClick = { onChange(day + 1) }, enabled = day < 31, modifier = Modifier.testTag("my_pay_day_plus")) {
                Icon(painterResource(R.drawable.symbol_add), contentDescription = stringResource(R.string.a11y_day_after), modifier = Modifier.size(20.dp))
            }
        }
        if (day > 28) {
            Text(stringResource(R.string.pays_short_month), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@StringRes
private fun MyPayKind.title() = when (this) {
    MyPayKind.GOVERNMENT -> R.string.pay_kind_government
    MyPayKind.NONE -> R.string.pay_kind_none
    MyPayKind.SEMIMONTHLY -> R.string.pay_kind_semimonthly
    MyPayKind.MONTHLY -> R.string.pay_kind_monthly
    MyPayKind.BIWEEKLY -> R.string.pay_kind_biweekly
    MyPayKind.WEEKLY -> R.string.pay_kind_weekly
}

@StringRes
private fun MyPayKind.hint() = when (this) {
    MyPayKind.GOVERNMENT, MyPayKind.NONE -> null
    MyPayKind.SEMIMONTHLY -> R.string.pay_hint_semimonthly
    MyPayKind.MONTHLY -> R.string.pay_hint_monthly
    MyPayKind.BIWEEKLY -> R.string.pay_hint_biweekly
    MyPayKind.WEEKLY -> R.string.pay_hint_weekly
}

/** "2026 y 2027": los años con fechas del Gobierno incluidos en la app. */
private fun governmentYears(resources: Resources): String {
    val years = PayDayConfig.years.map(Int::toString)
    return if (years.size < 2) years.joinToString()
        else resources.getString(R.string.list_and, years.dropLast(1).joinToString(", "), years.last())
}

/** Subtítulo del menú: qué pagos se marcan. */
internal fun PayCalendar.menuLabel(resources: Resources): String = resources.getString(when {
    !rule.isActive -> R.string.pay_menu_none
    else -> when (rule.kind) {
        MyPayKind.GOVERNMENT -> R.string.pay_menu_government
        MyPayKind.SEMIMONTHLY -> R.string.pay_kind_semimonthly
        MyPayKind.MONTHLY -> R.string.pay_kind_monthly
        MyPayKind.BIWEEKLY -> R.string.pay_kind_biweekly
        MyPayKind.WEEKLY -> R.string.pay_kind_weekly
        MyPayKind.NONE -> R.string.pay_menu_none
    }
})

/** El nombre de un pago para mostrar: las claves de [PayDayConfig] y [PayCalendar.MY_PAY], traducidas. */
internal fun payDisplayName(resources: Resources, key: String): String = when (key) {
    PayDayConfig.FIRST_PAY -> resources.getString(R.string.pay_first_half)
    PayDayConfig.SECOND_PAY -> resources.getString(R.string.pay_second_half)
    PayDayConfig.SCHOOL_SALARY -> resources.getString(R.string.pay_school_salary)
    PayDayConfig.AGUINALDO -> resources.getString(R.string.pay_aguinaldo)
    PayCalendar.MY_PAY -> resources.getString(R.string.pay_mine)
    else -> key
}

private val OPTION_INDENT = 40.dp
private val WEEK = listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
/** "mié 16 de diciembre": el día abreviado, sin el punto que agrega Java. */
private fun shortDate(resources: Resources, date: LocalDate) = resources.getString(R.string.pays_upcoming_date,
    date.dayOfWeek.getDisplayName(TextStyle.SHORT, appLocale).replace(".", ""), date.dayOfMonth,
    date.month.getDisplayName(TextStyle.FULL, appLocale))
