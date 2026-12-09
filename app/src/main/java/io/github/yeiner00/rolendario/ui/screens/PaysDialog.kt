package io.github.yeiner00.rolendario.ui.screens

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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.heading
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
 * Más opciones → Pagos: los del Gobierno (solo con los feriados de Costa Rica) y "Mi pago", una
 * regla sencilla con la que la app calcula todas las fechas. Debajo, los próximos pagos de ejemplo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaysDialog(
    governmentAvailable: Boolean,
    government: Boolean,
    rule: MyPayRule,
    holidays: HolidayCalendar,
    today: LocalDate,
    /** El año que se está viendo: si es posterior a los incluidos, la pantalla lo avisa. */
    visibleYear: Int,
    onSave: (government: Boolean, rule: MyPayRule) -> Unit,
    onDismiss: () -> Unit
) {
    var governmentDraft by rememberSaveable { mutableStateOf(government) }
    var kind by rememberSaveable { mutableStateOf(rule.kind) }
    var day by rememberSaveable { mutableIntStateOf(rule.day) }
    // La fecha de un pago se pide solo para "cada dos semanas"; de entrada, el viernes más reciente.
    var anchor by rememberSaveable {
        mutableStateOf((rule.anchor ?: today.with(TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY))).toString())
    }
    var weekday by rememberSaveable { mutableStateOf(rule.weekday) }
    var moveToWorkday by rememberSaveable { mutableStateOf(rule.moveToWorkday) }
    val draft = MyPayRule(kind, day, LocalDate.parse(anchor), weekday, moveToWorkday)
    val upcoming = remember(draft, holidays, today) { PayCalendar(false, draft, holidays).nextMyPays(today, 3) }

    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()
    var picker by remember(context) { mutableStateOf<DatePickerDialog?>(null) }
    DisposableEffect(context) { onDispose { picker?.dismiss() } }

    AlertDialog(
        containerColor = popupContainerColor(),
        onDismissRequest = onDismiss,
        title = { DialogFade(); Text("Pagos") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).testTag("pays_content"),
                verticalArrangement = Arrangement.spacedBy(Spacing.s)
            ) {
                Text(
                    "El calendario marca con un punto verde los días en que cobras.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (governmentAvailable) {
                    SectionTitle("Gobierno de Costa Rica")
                    Row(
                        Modifier.fillMaxWidth().clip(Radius.control)
                            .toggleable(value = governmentDraft, role = Role.Switch, onValueChange = { governmentDraft = it })
                            .testTag("government_pay_toggle").padding(vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Pagos del Gobierno", style = MaterialTheme.typography.bodyMedium)
                            Text("Quincenas, salario escolar y aguinaldo de ${governmentYears()}, según la Tesorería Nacional.",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = governmentDraft, onCheckedChange = null)
                    }
                    // Cada año se agregan en una actualización; hasta entonces el calendario no los marca.
                    if (governmentDraft && visibleYear > PayDayConfig.years.last()) {
                        Text(
                            "Las fechas de $visibleYear aún no están en la app. Llegan con una actualización " +
                                "cuando la Tesorería las publica.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.testTag("government_missing_year")
                        )
                    }
                    HorizontalDivider(Modifier.padding(vertical = Spacing.xs))
                }
                SectionTitle("Mi pago")
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    MyPayKind.entries.forEach { option ->
                        KindRow(option, selected = option == kind, onClick = { kind = option })
                        if (option == kind) when (option) {
                            MyPayKind.MONTHLY -> DayStepper(day, onChange = { day = it })
                            MyPayKind.BIWEEKLY -> Column(Modifier.padding(start = OPTION_INDENT)) {
                                Text("Un día en que cobraste o vas a cobrar:", style = MaterialTheme.typography.labelSmall,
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
                                ) { Text(LocalDate.parse(anchor).format(LongDate).replaceFirstChar { it.uppercase() }) }
                            }
                            MyPayKind.WEEKLY -> FlowRow(
                                Modifier.padding(start = OPTION_INDENT),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                            ) {
                                WEEK.forEach { option ->
                                    FilterChip(
                                        selected = option == weekday,
                                        onClick = { weekday = option },
                                        label = { Text(option.getDisplayName(TextStyle.SHORT, localeCR).replace(".", "")
                                            .replaceFirstChar { it.uppercase() }) },
                                        modifier = Modifier.testTag("my_pay_weekday_${option.value}")
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                }
                if (kind != MyPayKind.NONE) {
                    Row(
                        Modifier.fillMaxWidth().clip(Radius.control)
                            .toggleable(value = moveToWorkday, role = Role.Checkbox, onValueChange = { moveToWorkday = it })
                            .testTag("my_pay_move").padding(vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s)
                    ) {
                        Checkbox(checked = moveToWorkday, onCheckedChange = null)
                        Text("Si cae en fin de semana o feriado, se adelanta al día hábil anterior",
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                    if (upcoming.isNotEmpty()) {
                        Text(
                            "Próximos: " + upcoming.joinToString(", ", transform = ::shortDate),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("my_pay_upcoming")
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(governmentDraft, if (kind == MyPayKind.NONE) MyPayRule.NONE else draft) },
                modifier = Modifier.testTag("save_pays")
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("close_pays")) { Text("Cancelar") } },
        modifier = Modifier.popupBorder(popupBorder(), AlertDialogDefaults.shape).testTag("pays_dialog")
            .semantics { testTagsAsResourceId = true }
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = Spacing.xs).semantics { heading() })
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
            Text(kind.title(), style = MaterialTheme.typography.bodyMedium)
            kind.hint()?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Icon(painterResource(R.drawable.symbol_remove), contentDescription = "Un día antes", modifier = Modifier.size(20.dp))
            }
            Text("Día $day", style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("my_pay_day"))
            FilledTonalIconButton(onClick = { onChange(day + 1) }, enabled = day < 31, modifier = Modifier.testTag("my_pay_day_plus")) {
                Icon(painterResource(R.drawable.symbol_add), contentDescription = "Un día después", modifier = Modifier.size(20.dp))
            }
        }
        if (day > 28) {
            Text("Si el mes es más corto, el último día.", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun MyPayKind.title() = when (this) {
    MyPayKind.NONE -> "No marcar"
    MyPayKind.SEMIMONTHLY -> "Quincenal"
    MyPayKind.MONTHLY -> "Mensual"
    MyPayKind.BIWEEKLY -> "Cada dos semanas"
    MyPayKind.WEEKLY -> "Semanal"
}

private fun MyPayKind.hint() = when (this) {
    MyPayKind.NONE -> null
    MyPayKind.SEMIMONTHLY -> "El 15 y el último día del mes"
    MyPayKind.MONTHLY -> "Un día fijo del mes"
    MyPayKind.BIWEEKLY -> "Cada 14 días"
    MyPayKind.WEEKLY -> "Un día fijo de la semana"
}

/** "2026 y 2027": los años con fechas del Gobierno incluidos en la app. */
private fun governmentYears(): String {
    val years = PayDayConfig.years.map(Int::toString)
    return if (years.size < 2) years.joinToString() else years.dropLast(1).joinToString(", ") + " y " + years.last()
}

/** Subtítulo del menú: qué pagos se marcan. */
internal fun PayCalendar.menuLabel(): String {
    val mine = when (rule.kind) {
        MyPayKind.NONE -> null
        MyPayKind.SEMIMONTHLY -> "quincenal"
        MyPayKind.MONTHLY -> "mensual"
        MyPayKind.BIWEEKLY -> "cada dos semanas"
        MyPayKind.WEEKLY -> "semanal"
    }.takeIf { rule.isActive }
    return when {
        government && mine != null -> "Gobierno y $mine"
        government -> "Gobierno"
        mine != null -> mine.replaceFirstChar { it.uppercase() }
        else -> "Ninguno"
    }
}

private val OPTION_INDENT = 40.dp
private val WEEK = listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
private val LongDate = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", localeCR)
/** "mié 16 de diciembre": el día abreviado, sin el punto que agrega Java. */
private fun shortDate(date: LocalDate) =
    "${date.dayOfWeek.getDisplayName(TextStyle.SHORT, localeCR).replace(".", "")} ${date.dayOfMonth} de " +
        date.month.getDisplayName(TextStyle.FULL, localeCR)
