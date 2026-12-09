package io.github.yeiner00.rolendario.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.entity.ShiftChange
import io.github.yeiner00.rolendario.data.entity.withSavedPattern
import io.github.yeiner00.rolendario.utils.ShiftCalculator
import androidx.compose.ui.res.painterResource
import io.github.yeiner00.rolendario.ui.anim.applyDialogFade
import io.github.yeiner00.rolendario.ui.anim.rememberReducedMotion
import java.time.LocalDate

/**
 * Título numerado de cada paso de "Configurar rol": el número marca dónde empieza un paso y
 * dónde termina el anterior. El número es decorativo; TalkBack lee el título como encabezado.
 */
@Composable
internal fun StepTitle(
    number: Int,
    text: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleSmall
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center
        ) {
            Text("$number", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary)
        }
        Text(text, style = style, modifier = modifier.semantics { heading() })
    }
}

/**
 * Contenedor de cada paso, para que su límite se vea. Los pasos que se llenan o deciden van con
 * relleno; el resultado (la vista previa) va solo con borde: delimitado igual, pero se ve distinto.
 */
@Composable
internal fun StepCard(
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = if (outlined) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHighest,
        border = if (outlined) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** Lista los tramos guardados; el rol original no se borra (se reemplaza guardando sin fecha). */
@Composable
private fun RoleHistory(
    baseline: io.github.yeiner00.rolendario.data.entity.ShiftConfig,
    enabled: Boolean,
    onDeleteChange: (ShiftChange) -> Unit
) {
    Column(Modifier.fillMaxWidth().testTag("role_history"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        Text("Historial del rol", style = MaterialTheme.typography.labelMedium)
        Text("Rol original: ${roleSummary(baseline.base, baseline)}",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 4.dp))
        baseline.changes.forEach { change ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Desde ${change.effectiveFrom}: ${roleSummary(change.pattern, baseline)}",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = { onDeleteChange(change) }, enabled = enabled,
                    modifier = Modifier.testTag("delete_change_${change.effectiveFrom}")) { Text("Borrar") }
            }
        }
    }
}

@Composable
internal fun ShiftPatternSettings(
    draft: SettingsDraft,
    onDraftChange: (SettingsDraft) -> Unit,
    patternSaving: Boolean,
    today: LocalDate,
    historyBusy: Boolean = false,
    onDeleteChange: ((ShiftChange) -> Unit)? = null
) {
    val context = LocalContext.current
    val currentDraft by rememberUpdatedState(draft)
    val currentOnDraftChange by rememberUpdatedState(onDraftChange)
    val reducedMotion = rememberReducedMotion()
    val dateError = remember(draft.date) { validateReferenceDate(draft.date) }
    val nextChange = remember(draft.baseline.changes, today) {
        draft.baseline.changes.mapNotNull { change ->
            ShiftConfigRules.parseReferenceDate(change.effectiveFrom)?.let { it to change }
        }.filter { (date, _) -> date > today }.minByOrNull { it.first }?.second
    }
    var picker by remember(context) { mutableStateOf<DatePickerDialog?>(null) }
    DisposableEffect(context) { onDispose { picker?.dismiss() } }
    Column(Modifier.fillMaxWidth().testTag("config_rol_card"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        draft.currentRoleStart?.let { start ->
            Text("Rol vigente desde el $start.", style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("current_role_start"))
        }
        nextChange?.let { change ->
            Text("Próximo cambio guardado: ${change.effectiveFrom}. ${roleSummary(change.pattern, draft.baseline)}.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("next_role_change"))
        }
        RoleSegmentsEditor(draft, onDraftChange, enabled = !patternSaving)
        TodayQuestion(draft, onDraftChange, enabled = !patternSaving, today = today, onPickDate = {
            val parsed = runCatching { LocalDate.parse(draft.date) }.getOrElse { today }
            picker?.dismiss()
            picker = DatePickerDialog(context, { _, year, month, day ->
                currentOnDraftChange(currentDraft.withDate(LocalDate.of(year, month + 1, day).toString()))
            }, parsed.year, parsed.monthValue - 1, parsed.dayOfMonth).also {
                it.window?.applyDialogFade(reducedMotion)
                it.show()
            }
        })
        if (dateError != null) Text(dateError, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("reference_date_error").semantics { liveRegion = LiveRegionMode.Polite })
        // Paso 3: el check y lo que explica van juntos en su propia tarjeta, separados de la vista previa.
        StepCard(Modifier.testTag("apply_role_step")) {
            StepTitle(3, "¿Desde cuándo aplica?")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("apply_role_from_date")
                    .toggleable(value = draft.applyFromDate, enabled = !patternSaving, role = Role.Checkbox,
                        onValueChange = { onDraftChange(draft.copy(applyFromDate = it)) })
            ) {
                Checkbox(checked = draft.applyFromDate, onCheckedChange = null, enabled = !patternSaving)
                Text("Aplicar solo a partir de esta fecha", modifier = Modifier.padding(start = 12.dp),
                    style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                if (draft.applyFromDate) "El nuevo rol empieza ese día. Los días anteriores conservan el rol que tenían."
                else "El nuevo rol reemplaza todo el calendario, incluido el pasado. Márcalo si cambiaste de rol " +
                    "y quieres conservar los días anteriores.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("apply_role_mode_help")
            )
            val replacedMessage = remember(draft.baseline.changes, draft.date, draft.applyFromDate) {
                if (draft.applyFromDate) replacedChangesMessage(replacedChanges(draft.baseline, draft.date)) else null
            }
            replacedMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("replaced_changes_warning").semantics { liveRegion = LiveRegionMode.Polite })
            }
            // Muestra antes de guardar qué días previos cambian (p. ej. salida a mitad de rol).
            val pattern = remember(draft) { draft.toPattern() }
            val transitionMessage = remember(draft.baseline, pattern, draft.date, draft.applyFromDate) {
                if (draft.applyFromDate && pattern != null) {
                    transitionPreviewMessage(transitionPreview(draft.baseline, pattern, draft.date))
                } else null
            }
            transitionMessage?.let {
                Text(it, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("transition_days_notice").semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
        RolePreview(draft, today)
        if (onDeleteChange != null && draft.baseline.changes.isNotEmpty()) {
            RoleHistory(draft.baseline, enabled = !patternSaving && !historyBusy, onDeleteChange = onDeleteChange)
        }
    }
}

/**
 * "¿Qué te toca hoy?": la persona dice qué tramo le toca un día y cuál día de ese tramo es, y la
 * app calcula el ancla. Con "Aplicar solo a partir de esta fecha" el día es el inicio del rol nuevo.
 */
@Composable
private fun TodayQuestion(
    draft: SettingsDraft,
    onDraftChange: (SettingsDraft) -> Unit,
    enabled: Boolean,
    today: LocalDate,
    onPickDate: () -> Unit
) {
    val choices = draft.segmentChoices()
    val selected = draft.selectedSegment()
    val day = draft.answeredDay()
    val days = choices[selected].days
    val isToday = draft.date == today.toString()
    val parsed = ShiftConfigRules.parseReferenceDate(draft.date)
    val pattern = remember(draft) { draft.toPattern() }
    // Confirma la respuesta con lo que pintaría el calendario: el bloque de trabajo de ese día
    // o, si es libre, cuándo vuelve a empezar el trabajo.
    val summary = remember(draft.baseline, pattern, draft.applyFromDate, draft.date, today) {
        if (pattern == null || parsed == null) return@remember null
        runCatching {
            val saved = draft.baseline.withSavedPattern(pattern, draft.date.takeIf { draft.applyFromDate })
            fun day(date: LocalDate) = shortDayLabel(date, today.year).replaceFirstChar { it.lowercase(localeCR) }
            if (ShiftCalculator.isWorkDay(parsed, saved)) {
                val block = ShiftCalculator.blockContaining(parsed, saved)
                "Bloque de trabajo: del ${day(block.start)} al ${day(block.endInclusive)}."
            } else "Próximo inicio de trabajo: ${day(ShiftCalculator.nextWorkStart(saved, parsed))}."
        }.getOrNull()
    }
    StepCard(Modifier.testTag("anchor_question")) {
        StepTitle(2, if (isToday && !draft.applyFromDate) "¿Qué te toca hoy?" else "¿Qué te toca ese día?",
            modifier = Modifier.testTag("anchor_question_title"))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.weight(1f).heightIn(min = 48.dp).testTag("reference_date_picker")
                    .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Elegir otro día") { onPickDate() },
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    when {
                        draft.applyFromDate -> "El nuevo rol empieza el"
                        isToday -> "Hoy"
                        else -> "Otro día"
                    },
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("reference_date_label")
                )
                Text(parsed?.let { shortDayLabel(it, today.year) } ?: draft.date,
                    style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("reference_date_value"))
            }
            if (isToday) {
                TextButton(onClick = onPickDate, enabled = enabled, modifier = Modifier.testTag("anchor_other_day_button")) {
                    Text("Otro día")
                }
            } else if (!draft.applyFromDate) {
                TextButton(onClick = { onDraftChange(draft.withDate(today.toString())) }, enabled = enabled,
                    modifier = Modifier.testTag("anchor_today_button")) { Text("Hoy") }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            choices.forEachIndexed { index, segment ->
                FilterChip(
                    selected = index == selected, enabled = enabled,
                    onClick = { onDraftChange(draft.copy(segment = index, answerEdited = true)) },
                    label = { Text(draft.displayName(segment)) },
                    leadingIcon = if (index == selected) {
                        { Icon(painterResource(R.drawable.symbol_check), contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                    } else null,
                    modifier = Modifier.testTag("anchor_segment_$index")
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("¿Cuál día de ese tramo?", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            IconButton(
                onClick = { onDraftChange(draft.copy(dayOfSegment = day - 1, answerEdited = true)) },
                enabled = enabled && day > 1, modifier = Modifier.testTag("anchor_day_previous")
            ) { Icon(painterResource(R.drawable.symbol_keyboard_arrow_left), contentDescription = "Día anterior del tramo") }
            Text("${ordinal(day)} de $days", style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.widthIn(min = 64.dp).testTag("anchor_day_value")
                    .semantics { liveRegion = LiveRegionMode.Polite },
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton(
                onClick = { onDraftChange(draft.copy(dayOfSegment = day + 1, answerEdited = true)) },
                enabled = enabled && day < days, modifier = Modifier.testTag("anchor_day_next")
            ) { Icon(painterResource(R.drawable.symbol_keyboard_arrow_right), contentDescription = "Día siguiente del tramo") }
        }
        summary?.let {
            Text(it,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("anchor_summary"))
        }
    }
}
