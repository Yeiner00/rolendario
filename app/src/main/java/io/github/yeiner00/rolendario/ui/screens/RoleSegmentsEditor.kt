package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import io.github.yeiner00.rolendario.ui.theme.FREE_COLOR
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.WORK_COLOR
import io.github.yeiner00.rolendario.ui.theme.stateLegendColor
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.TextStyle as JavaTextStyle

/**
 * Resumen de un rol para el historial y los avisos: "8 días de trabajo y 8 libres" para un rol
 * clásico sin nombres propios; si no, sus tramos ("Día ×2, Noche ×2, Libre ×4").
 */
internal fun roleSummary(resources: Resources, pattern: ShiftPattern, config: ShiftConfig): String =
    if (pattern.isClassic && pattern.segments.all { it.name == null }) roleSummary(resources, pattern.workDays, pattern.freeDays)
    else pattern.segments.joinToString(", ") { "${config.nameOf(it)} ×${it.days}" }

internal fun roleSummary(resources: Resources, work: Int, free: Int): String = resources.getString(R.string.role_summary,
    resources.getQuantityString(R.plurals.role_work_days, work, work), resources.getQuantityString(R.plurals.role_free_days, free, free))

/**
 * Editor del ciclo: atajos, una fila por tramo (color, nombre, −×N+, eliminar y, si es de trabajo,
 * su horario) y "Agregar tramo".
 * Los errores se muestran en línea y ningún control se deshabilita por ellos.
 */
@Composable
internal fun RoleSegmentsEditor(
    draft: SettingsDraft, onDraftChange: (SettingsDraft) -> Unit, enabled: Boolean, pickTime: TimePicker? = null
) {
    val resources = LocalResources.current
    val shortcuts = remember(resources) { roleShortcuts(resources) }
    StepCard(Modifier.testTag("role_segments_editor")) {
        StepTitle(1, stringResource(R.string.role_step_cycle))
        Text(stringResource(R.string.role_shortcuts), style = MaterialTheme.typography.labelMedium)
        // Los cuatro atajos caben en una línea: sin ícono de check (el elegido ya va relleno) y con
        // menos separación. FlowRow solo baja alguno si la letra del teléfono es muy grande.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            shortcuts.forEach { shortcut ->
                val selected = draft.matches(shortcut)
                FilterChip(
                    selected = selected, enabled = enabled,
                    onClick = { onDraftChange(draft.withShortcut(shortcut)) },
                    label = { Text(shortcut.label, maxLines = 1) },
                    modifier = Modifier.testTag("shortcut_${shortcut.key}")
                        .semantics { contentDescription = "${shortcut.label}: ${shortcut.description}" }
                )
            }
        }
        Text(stringResource(R.string.role_segments), style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.semantics { heading() })
        draft.segments.forEachIndexed { index, segment ->
            SegmentRow(draft, index, segment, enabled, pickTime, onDraftChange)
        }
        TextButton(onClick = { onDraftChange(draft.withAddedSegment { resources.getString(R.string.segment_numbered, it) }) }, enabled = enabled,
            modifier = Modifier.testTag("add_segment_button")) {
            Icon(painterResource(R.drawable.symbol_add), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.role_add_segment))
        }
        draft.cycleProblem()?.let {
            Text(it.resolve(LocalResources.current), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("cycle_error").semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

@Composable
private fun SegmentRow(
    draft: SettingsDraft,
    index: Int,
    segment: ShiftSegment,
    enabled: Boolean,
    pickTime: TimePicker?,
    onDraftChange: (SettingsDraft) -> Unit
) {
    val name = draft.displayName(segment)
    val resources = LocalResources.current
    val daysError = segment.days !in ShiftConfigRules.dayRange
    // Una sola fila por tramo: nombre con su color dentro del campo, −×N+ y eliminar.
    // El horario de un tramo de trabajo va debajo, y ahí mismo se cambia.
    Column(Modifier.fillMaxWidth().testTag("segment_row_$index")) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = segment.name.orEmpty(), onValueChange = { onDraftChange(draft.withName(index, it)) },
                enabled = enabled, singleLine = true,
                label = { Text(stringResource(if (segment.isWork) R.string.role_work_segment else R.string.role_free_segment), maxLines = 1) },
                placeholder = { Text(draft.baseline.nameOf(segment.copy(name = null)), maxLines = 1) },
                trailingIcon = { SegmentColorButton(draft, index, segment, name, enabled, onDraftChange) },
                modifier = Modifier.weight(1f).testTag("segment_name_$index")
            )
            IconButton(onClick = { onDraftChange(draft.withDays(index, segment.days - 1)) }, enabled = enabled,
                modifier = Modifier.testTag("segment_days_minus_$index")) {
                Icon(painterResource(R.drawable.symbol_remove), contentDescription = stringResource(R.string.a11y_segment_minus, name))
            }
            Text(
                "×${segment.days}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                color = if (daysError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.widthIn(min = 40.dp).testTag("segment_days_$index").semantics {
                    contentDescription = resources.getString(R.string.a11y_segment_days, name,
                        resources.getQuantityString(R.plurals.days, segment.days, segment.days))
                    liveRegion = LiveRegionMode.Polite
                    if (daysError) error(resources.getString(R.string.a11y_days_range, ShiftConfigRules.MIN_DAYS, ShiftConfigRules.MAX_DAYS))
                }
            )
            IconButton(onClick = { onDraftChange(draft.withDays(index, segment.days + 1)) }, enabled = enabled,
                modifier = Modifier.testTag("segment_days_plus_$index")) {
                Icon(painterResource(R.drawable.symbol_add), contentDescription = stringResource(R.string.a11y_segment_plus, name))
            }
            IconButton(onClick = { onDraftChange(draft.withoutSegment(index)) }, enabled = enabled,
                modifier = Modifier.testTag("segment_delete_$index")) {
                Icon(painterResource(R.drawable.symbol_delete), contentDescription = stringResource(R.string.a11y_segment_delete, name))
            }
        }
        if (segment.isWork) SegmentHours(index, name, remember(segment.hours) { GuardHours.parse(segment.hours) },
            enabled, pickTime) { onDraftChange(draft.withHours(index, it)) }
    }
}

/** El horario de un turno: tocarlo lo cambia y la ✕ lo quita; sin él, "Agregar horario". */
@Composable
private fun SegmentHours(
    index: Int,
    name: String,
    hours: GuardHours?,
    enabled: Boolean,
    pickTime: TimePicker?,
    onChange: (GuardHours?) -> Unit
) {
    val pickHours = rememberHoursPicker(pickTime, fullDay = true, onPicked = onChange)
    val use24 = LocalUse24Hour.current
    // Con letra grande la línea se parte entre las dos horas, nunca entre "7:00" y "p. m.".
    val label = if (hours == null) stringResource(R.string.role_add_hours)
        else listOf(hours.start, hours.end).joinToString(" – ") { displayTime(it, use24).replace(' ', '\u00A0') }
    val hint = when {
        hours == null || hours.end > hours.start -> null
        hours.end == hours.start -> stringResource(R.string.role_hours_full_day)
        else -> stringResource(R.string.mark_ends_next_day)
    }
    val description = if (hours == null) stringResource(R.string.a11y_segment_add_hours, name)
        else stringResource(R.string.a11y_segment_hours, name, listOfNotNull(label, hint).joinToString(", "))
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            onClick = {
                // Al mover el inicio se propone el fin que conserva la duración del turno.
                val length = hours?.let { Duration.between(it.start, it.end) } ?: Duration.ofHours(12)
                pickHours(hours?.start ?: LocalTime.of(7, 0)) { start -> start.plus(length) }
            },
            enabled = enabled,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier.weight(1f, fill = false).heightIn(min = 48.dp).testTag("segment_hours_$index")
                .semantics { contentDescription = description }
        ) {
            ClockIcon()
            Column(Modifier.padding(start = 8.dp)) {
                Text(label)
                if (hint != null) Text(hint, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (hours != null) IconButton(onClick = { onChange(null) }, enabled = enabled,
            modifier = Modifier.testTag("segment_hours_remove_$index")) {
            Icon(painterResource(R.drawable.symbol_close), stringResource(R.string.a11y_segment_remove_hours, name),
                Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Muestra el color del tramo; abre la paleta del tema y si el tramo cuenta como trabajo o libre. */
@Composable
private fun SegmentColorButton(
    draft: SettingsDraft,
    index: Int,
    segment: ShiftSegment,
    name: String,
    enabled: Boolean,
    onDraftChange: (SettingsDraft) -> Unit
) {
    val appearance = LocalCalendarAppearance.current
    val colorIndex = segment.color ?: if (segment.isWork) WORK_COLOR else FREE_COLOR
    var open by remember { mutableStateOf(false) }
    val colorNames = stringArrayResource(R.array.state_color_names)
    val colorDescription = stringResource(R.string.a11y_segment_color, name, colorNames[colorIndex])
    Box {
        Box(
            Modifier.size(48.dp).clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = stringResource(R.string.a11y_change_color)) { open = true }
                .semantics { contentDescription = colorDescription }
                .testTag("segment_color_$index"),
            contentAlignment = Alignment.Center
        ) {
            ColorSwatch(appearance.stateLegendColor(colorIndex, segment.isWork), Modifier.size(28.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.testTag("segment_color_menu")) {
            colorNames.forEachIndexed { color, colorName ->
                DropdownMenuItem(
                    text = { Text(colorName) },
                    leadingIcon = { ColorSwatch(appearance.stateLegendColor(color, segment.isWork), Modifier.size(20.dp)) },
                    trailingIcon = if (color == colorIndex) {
                        { Icon(painterResource(R.drawable.symbol_check), contentDescription = stringResource(R.string.a11y_chosen)) }
                    } else null,
                    onClick = { open = false; onDraftChange(draft.withColor(index, color)) },
                    modifier = Modifier.testTag("segment_color_option_$color")
                )
            }
            HorizontalDivider()
            listOf(true, false).forEach { work ->
                DropdownMenuItem(
                    text = { Text(stringResource(if (work) R.string.role_counts_work else R.string.role_counts_free)) },
                    trailingIcon = if (work == segment.isWork) {
                        { Icon(painterResource(R.drawable.symbol_check), contentDescription = stringResource(R.string.a11y_chosen)) }
                    } else null,
                    onClick = { open = false; onDraftChange(draft.withKind(index, work)) },
                    modifier = Modifier.testTag(if (work) "segment_kind_work" else "segment_kind_free")
                )
            }
        }
    }
}

@Composable
private fun ColorSwatch(color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Box(modifier.clip(CircleShape).background(color)
        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
}

/**
 * Vista previa en vivo: la tira del ciclo con el color de cada tramo y el mes del día respondido,
 * tal como lo pintaría el calendario al guardar.
 */
@Composable
internal fun RolePreview(draft: SettingsDraft, today: LocalDate) {
    val pattern = remember(draft) { draft.toPattern() } ?: return
    val config = remember(draft.baseline, pattern, draft.applyFromDate, draft.date) {
        runCatching { draft.baseline.withSavedPattern(pattern, draft.date.takeIf { draft.applyFromDate }) }.getOrNull()
    } ?: return
    val answered = ShiftConfigRules.parseReferenceDate(draft.date) ?: today
    // Resultado, no un paso que se responde: cuadro solo con borde, sin relleno.
    StepCard(Modifier.testTag("role_preview"), outlined = true) {
        StepTitle(4, stringResource(R.string.role_step_preview))
        Text(stringResource(R.string.role_preview_hint), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        CycleStrip(pattern.segments, config)
        PreviewMonth(YearMonth.from(answered), config, answered)
    }
}

@Composable
private fun CycleStrip(segments: List<ShiftSegment>, config: ShiftConfig) {
    val appearance = LocalCalendarAppearance.current
    val palette = remember(appearance) { CellPalette(appearance) }
    val description = pluralStringResource(R.plurals.a11y_cycle, segments.sumOf { it.days }, segments.sumOf { it.days },
        segments.joinToString(", ") { "${config.nameOf(it)} ${it.days}" })
    // Cada tramo lleva su propia forma redondeada, igual que las celdas del mes: si se recortara la
    // fila entera, el borde de cada tramo quedaría cortado en las esquinas.
    val shape = RoundedCornerShape(6.dp)
    Row(
        Modifier.fillMaxWidth().height(32.dp).testTag("role_preview_strip")
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        segments.forEach { segment ->
            val colors = palette.of(segment.isWork, segment.colorIndex())
            Box(
                Modifier.weight(segment.days.toFloat()).fillMaxHeight().clip(shape).background(colors.background)
                    .border(1.dp, colors.markers.background.copy(alpha = 0.6f), shape),
                contentAlignment = Alignment.Center
            ) {
                Text("${segment.days}", color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PreviewMonth(month: YearMonth, config: ShiftConfig, answered: LocalDate) {
    val appearance = LocalCalendarAppearance.current
    val palette = remember(appearance) { CellPalette(appearance) }
    val dates = remember(month) { visibleGridDates(month) }
    val looks = remember(dates, config) { dayLooks(dates, config) }
    val title = month.month.getDisplayName(JavaTextStyle.FULL, appLocale).replaceFirstChar { it.titlecase(appLocale) } +
        " ${month.year}"
    val previewDescription = stringResource(R.string.a11y_preview_of, title)
    val initials = stringArrayResource(R.array.weekdays_initial)
    Column(
        Modifier.fillMaxWidth().testTag("role_preview_month")
            .clearAndSetSemantics { contentDescription = previewDescription },
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Row(Modifier.fillMaxWidth()) {
            initials.forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // Solo las semanas que tocan el mes.
        val weeks = (0 until 6).filter { week -> (0 until 7).any { YearMonth.from(dates[week * 7 + it]) == month } }
        weeks.forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (day in 0 until 7) {
                    val i = week * 7 + day
                    val date = dates[i]
                    val inMonth = YearMonth.from(date) == month
                    val colors = palette.of(looks[i])
                    Box(
                        Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(6.dp))
                            .then(if (inMonth) Modifier.background(colors.background) else Modifier)
                            .then(if (inMonth && date == answered) Modifier.border(2.dp, colors.selection, RoundedCornerShape(6.dp)) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        if (inMonth) {
                            Text("${date.dayOfMonth}", color = colors.text, fontSize = 12.sp, maxLines = 1)
                            looks[i].letter?.let {
                                Text(it, color = colors.text, fontSize = 7.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
