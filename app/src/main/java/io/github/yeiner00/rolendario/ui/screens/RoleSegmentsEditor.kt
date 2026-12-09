package io.github.yeiner00.rolendario.ui.screens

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
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.entity.ShiftSegment
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import io.github.yeiner00.rolendario.ui.theme.FREE_COLOR
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.WORK_COLOR
import io.github.yeiner00.rolendario.ui.theme.stateLegendColor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JavaTextStyle

/** Nombre de cada color de la paleta de estados, para el menú y TalkBack. */
internal val StateColorNames = listOf("Color de trabajo", "Color de libres", "Violeta", "Verde azulado", "Coral", "Salvia")

/**
 * Resumen de un rol para el historial y los avisos: "8 días de trabajo y 8 libres" para un rol
 * clásico sin nombres propios; si no, sus tramos ("Día ×2, Noche ×2, Libre ×4").
 */
internal fun roleSummary(pattern: ShiftPattern, config: ShiftConfig): String =
    if (pattern.isClassic && pattern.segments.all { it.name == null }) roleSummary(pattern.workDays, pattern.freeDays)
    else pattern.segments.joinToString(", ") { "${config.nameOf(it)} ×${it.days}" }

internal fun roleSummary(work: Int, free: Int) =
    "$work ${if (work == 1) "día" else "días"} de trabajo y $free ${if (free == 1) "libre" else "libres"}"

/**
 * Editor del ciclo: atajos, una fila por tramo (color, nombre, −×N+, eliminar) y "Agregar tramo".
 * Los errores se muestran en línea y ningún control se deshabilita por ellos.
 */
@Composable
internal fun RoleSegmentsEditor(draft: SettingsDraft, onDraftChange: (SettingsDraft) -> Unit, enabled: Boolean) {
    StepCard(Modifier.testTag("role_segments_editor")) {
        StepTitle(1, "Arma tu ciclo")
        Text("Atajos", style = MaterialTheme.typography.labelMedium)
        // Los cuatro atajos caben en una línea: sin ícono de check (el elegido ya va relleno) y con
        // menos separación. FlowRow solo baja alguno si la letra del teléfono es muy grande.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            RoleShortcuts.forEach { shortcut ->
                val selected = draft.matches(shortcut)
                FilterChip(
                    selected = selected, enabled = enabled,
                    onClick = { onDraftChange(draft.withShortcut(shortcut)) },
                    label = { Text(shortcut.label, maxLines = 1) },
                    modifier = Modifier.testTag("shortcut_${shortcut.label}")
                        .semantics { contentDescription = "${shortcut.label}: ${shortcut.description}" }
                )
            }
        }
        Text("Tramos del ciclo", style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.semantics { heading() })
        draft.segments.forEachIndexed { index, segment ->
            SegmentRow(draft, index, segment, enabled, onDraftChange)
        }
        TextButton(onClick = { onDraftChange(draft.withAddedSegment()) }, enabled = enabled,
            modifier = Modifier.testTag("add_segment_button")) {
            Icon(painterResource(R.drawable.symbol_add), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Agregar tramo")
        }
        draft.cycleProblem()?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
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
    onDraftChange: (SettingsDraft) -> Unit
) {
    val name = draft.displayName(segment)
    val daysError = segment.days !in ShiftConfigRules.dayRange
    // Una sola fila por tramo: nombre con su color dentro del campo, −×N+ y eliminar.
    // El horario, si lo tiene, va debajo del campo en letra pequeña.
    Column(Modifier.fillMaxWidth().testTag("segment_row_$index")) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = segment.name.orEmpty(), onValueChange = { onDraftChange(draft.withName(index, it)) },
                enabled = enabled, singleLine = true,
                label = { Text(if (segment.isWork) "Tramo de trabajo" else "Tramo libre", maxLines = 1) },
                placeholder = { Text(draft.baseline.nameOf(segment.copy(name = null)), maxLines = 1) },
                trailingIcon = { SegmentColorButton(draft, index, segment, name, enabled, onDraftChange) },
                supportingText = hoursLabel(segment.hours)?.let { hours -> { Text(hours, maxLines = 1) } },
                modifier = Modifier.weight(1f).testTag("segment_name_$index")
            )
            IconButton(onClick = { onDraftChange(draft.withDays(index, segment.days - 1)) }, enabled = enabled,
                modifier = Modifier.testTag("segment_days_minus_$index")) {
                Icon(painterResource(R.drawable.symbol_remove), contentDescription = "Un día menos de $name")
            }
            Text(
                "×${segment.days}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                color = if (daysError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.widthIn(min = 40.dp).testTag("segment_days_$index").semantics {
                    contentDescription = "$name: ${segment.days} ${if (segment.days == 1) "día" else "días"}"
                    liveRegion = LiveRegionMode.Polite
                    if (daysError) error("Entre ${ShiftConfigRules.MIN_DAYS} y ${ShiftConfigRules.MAX_DAYS} días")
                }
            )
            IconButton(onClick = { onDraftChange(draft.withDays(index, segment.days + 1)) }, enabled = enabled,
                modifier = Modifier.testTag("segment_days_plus_$index")) {
                Icon(painterResource(R.drawable.symbol_add), contentDescription = "Un día más de $name")
            }
            IconButton(onClick = { onDraftChange(draft.withoutSegment(index)) }, enabled = enabled,
                modifier = Modifier.testTag("segment_delete_$index")) {
                Icon(painterResource(R.drawable.symbol_delete), contentDescription = "Eliminar el tramo $name")
            }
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
    Box {
        Box(
            Modifier.size(48.dp).clip(CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Cambiar color o tipo") { open = true }
                .semantics { contentDescription = "Color de $name: ${StateColorNames[colorIndex]}" }
                .testTag("segment_color_$index"),
            contentAlignment = Alignment.Center
        ) {
            ColorSwatch(appearance.stateLegendColor(colorIndex, segment.isWork), Modifier.size(28.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.testTag("segment_color_menu")) {
            StateColorNames.forEachIndexed { color, colorName ->
                DropdownMenuItem(
                    text = { Text(colorName) },
                    leadingIcon = { ColorSwatch(appearance.stateLegendColor(color, segment.isWork), Modifier.size(20.dp)) },
                    trailingIcon = if (color == colorIndex) {
                        { Icon(painterResource(R.drawable.symbol_check), contentDescription = "Elegido") }
                    } else null,
                    onClick = { open = false; onDraftChange(draft.withColor(index, color)) },
                    modifier = Modifier.testTag("segment_color_option_$color")
                )
            }
            HorizontalDivider()
            listOf(true, false).forEach { work ->
                DropdownMenuItem(
                    text = { Text(if (work) "Cuenta como trabajo" else "Cuenta como libre") },
                    trailingIcon = if (work == segment.isWork) {
                        { Icon(painterResource(R.drawable.symbol_check), contentDescription = "Elegido") }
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
        StepTitle(4, "Vista previa")
        Text("Así se pintará el calendario al guardar.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        CycleStrip(pattern.segments, config)
        PreviewMonth(YearMonth.from(answered), config, answered)
    }
}

@Composable
private fun CycleStrip(segments: List<ShiftSegment>, config: ShiftConfig) {
    val appearance = LocalCalendarAppearance.current
    val palette = remember(appearance) { CellPalette(appearance) }
    val description = "Ciclo de ${segments.sumOf { it.days }} días: " +
        segments.joinToString(", ") { "${config.nameOf(it)} ${it.days}" }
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
    val title = month.month.getDisplayName(JavaTextStyle.FULL, localeCR).replaceFirstChar { it.titlecase(localeCR) } +
        " ${month.year}"
    Column(
        Modifier.fillMaxWidth().testTag("role_preview_month")
            .clearAndSetSemantics { contentDescription = "Vista previa de $title" },
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Row(Modifier.fillMaxWidth()) {
            listOf("D", "L", "K", "M", "J", "V", "S").forEach {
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
