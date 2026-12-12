package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.ui.res.pluralStringResource
import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.data.entity.MarkDraft
import io.github.yeiner00.rolendario.ui.theme.Spacing
import java.time.LocalTime

/** Una marca lista para agregar de un toque; las guardias vuelven con su id de siempre. */
internal data class MarkSuggestion(val draft: MarkDraft, val id: String? = null)

/** Las sugerencias en el idioma de la app; las guardias primero, luego horas extra, disponibilidad… */
internal fun markSuggestions(resources: Resources) = listOf(
    MarkSuggestion(Mark.guard(GuardShift.DAY, name = resources.getString(R.string.mark_guard_day)).draft, GuardShift.DAY.name),
    MarkSuggestion(Mark.guard(GuardShift.NIGHT, name = resources.getString(R.string.mark_guard_night)).draft, GuardShift.NIGHT.name),
    MarkSuggestion(MarkDraft(resources.getString(R.string.mark_overtime), "clock",
        resources.getString(R.string.mark_overtime_letters), "green")),
    MarkSuggestion(MarkDraft(resources.getString(R.string.mark_on_call), "phone", color = "teal")),
    MarkSuggestion(MarkDraft(resources.getString(R.string.mark_double_shift), "groups",
        resources.getString(R.string.mark_double_shift_letters), "red")),
    MarkSuggestion(MarkDraft(resources.getString(R.string.mark_training), "school", color = "brown"))
)

/** Las sugerencias que todavía se pueden agregar: ninguna marca del catálogo lleva su nombre. */
internal fun availableSuggestions(marks: List<Mark>, suggestions: List<MarkSuggestion>) =
    suggestions.filter { it.draft.problem(marks) == null }

private const val LIST = "list"
private const val NEW = "new"
private const val EDIT = "edit:"
private const val DELETE = "delete:"

/**
 * Más opciones → Marcas: el catálogo en su orden (que es también el de las insignias en la
 * celda), con sugerencias de un toque, y el formulario para crear, editar o eliminar una marca.
 * Todo en un mismo diálogo; atrás vuelve un paso.
 */
@Composable
internal fun MarksDialog(
    marks: List<Mark>,
    uses: Map<String, Int>,
    onCreate: (MarkDraft, String?) -> Unit,
    onUpdate: (String, MarkDraft) -> Unit,
    onMove: (String, Int) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
    pickTime: TimePicker = rememberAppTimePicker()
) {
    var screen by rememberSaveable { mutableStateOf(LIST) }
    val markId = screen.substringAfter(':', "").ifEmpty { null }
    val mark = markId?.let { id -> marks.firstOrNull { it.id == id } }
    // Si la marca dejó de existir mientras se editaba, se vuelve a la lista.
    val current = if (markId != null && mark == null) LIST else screen
    when {
        current == NEW || current.startsWith(EDIT) -> MarkForm(
            mark = mark, marks = marks, formKey = current, pickTime = pickTime,
            onSave = { draft ->
                if (mark == null) onCreate(draft, null) else onUpdate(mark.id, draft)
                screen = LIST
            },
            onDelete = { screen = DELETE + mark!!.id },
            onBack = { screen = LIST }
        )
        current.startsWith(DELETE) -> DeleteMarkConfirm(
            mark = mark!!, uses = uses[mark.id] ?: 0,
            onConfirm = { onDelete(mark.id); screen = LIST },
            onBack = { screen = EDIT + mark.id }
        )
        else -> MarkList(
            marks = marks, uses = uses,
            onEdit = { screen = EDIT + it.id },
            onNew = { screen = NEW },
            onSuggestion = { onCreate(it.draft, it.id) },
            onMove = onMove,
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun MarkList(
    marks: List<Mark>,
    uses: Map<String, Int>,
    onEdit: (Mark) -> Unit,
    onNew: () -> Unit,
    onSuggestion: (MarkSuggestion) -> Unit,
    onMove: (String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val resources = LocalResources.current
    // La lista de marcas puede cambiar sin cambiar de instancia: se filtra en cada composición.
    val allSuggestions = remember(resources) { markSuggestions(resources) }
    val suggestions = availableSuggestions(marks, allSuggestions)
    NoteDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_marks)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).testTag("marks_dialog"),
                verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                if (marks.isEmpty()) {
                    Text(stringResource(R.string.marks_intro),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                } else {
                    marks.forEachIndexed { index, mark ->
                        MarkRow(mark, uses[mark.id] ?: 0, index, marks.lastIndex, onEdit, onMove)
                    }
                }
                TextButton(onClick = onNew, modifier = Modifier.testTag("mark_new")) {
                    Icon(painterResource(R.drawable.symbol_add), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.s))
                    Text(stringResource(R.string.mark_new))
                }
                if (suggestions.isNotEmpty()) {
                    Text(stringResource(R.string.mark_suggestions), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() })
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        suggestions.forEach { suggestion ->
                            val name = suggestion.draft.name
                            AssistChip(
                                onClick = { onSuggestion(suggestion) },
                                label = { Text(name) },
                                leadingIcon = { MarkBadge(suggestion.draft.toMark(name, 0), size = 18.dp) },
                                modifier = Modifier.testTag("mark_suggestion_$name")
                                    .semantics { contentDescription = resources.getString(R.string.a11y_add_named, name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("marks_done")) { Text(stringResource(R.string.done)) } },
        dismissButton = {}
    )
}

@Composable
private fun MarkRow(mark: Mark, uses: Int, index: Int, last: Int, onEdit: (Mark) -> Unit, onMove: (String, Int) -> Unit) {
    val details = listOfNotNull(displayHours(mark.hours, LocalUse24Hour.current), usesText(LocalResources.current, uses).takeIf { uses > 0 }).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
            .clickable(onClickLabel = stringResource(R.string.a11y_edit_mark)) { onEdit(mark) }
            .padding(start = Spacing.s).testTag("mark_row_${mark.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MarkBadge(mark, size = 28.dp)
        Column(Modifier.weight(1f).padding(horizontal = Spacing.m, vertical = Spacing.s)) {
            Text(mark.name, style = MaterialTheme.typography.bodyLarge)
            if (details.isNotEmpty()) {
                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // Flechas en lugar de arrastrar: se alcanzan con TalkBack y no compiten con el desplazamiento.
        IconButton(onClick = { onMove(mark.id, index - 1) }, enabled = index > 0,
            modifier = Modifier.testTag("mark_up_${mark.id}")) {
            Icon(painterResource(R.drawable.symbol_keyboard_arrow_right), contentDescription = stringResource(R.string.a11y_move_up, mark.name),
                modifier = Modifier.rotate(-90f))
        }
        IconButton(onClick = { onMove(mark.id, index + 1) }, enabled = index < last,
            modifier = Modifier.testTag("mark_down_${mark.id}")) {
            Icon(painterResource(R.drawable.symbol_keyboard_arrow_right), contentDescription = stringResource(R.string.a11y_move_down, mark.name),
                modifier = Modifier.rotate(90f))
        }
    }
}

// Espacio duro: "4 registros" no se parte entre dos líneas.
internal fun usesText(resources: Resources, uses: Int): String = resources.getQuantityString(R.plurals.mark_uses, uses, uses)

/** Crear ([mark] null) o editar una marca; [formKey] reinicia el borrador al cambiar de marca. */
@Composable
private fun MarkForm(
    mark: Mark?,
    marks: List<Mark>,
    formKey: String,
    pickTime: TimePicker,
    onSave: (MarkDraft) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val start = mark?.draft ?: MarkDraft("", "star", color = firstFreeColor(marks))
    var name by rememberSaveable(formKey) { mutableStateOf(start.name) }
    var icon by rememberSaveable(formKey) { mutableStateOf(start.icon) }
    var useLetters by rememberSaveable(formKey) { mutableStateOf(start.letters != null) }
    var letters by rememberSaveable(formKey) { mutableStateOf(start.letters.orEmpty()) }
    var color by rememberSaveable(formKey) { mutableStateOf(start.color) }
    var withHours by rememberSaveable(formKey) { mutableStateOf(start.hours != null) }
    var hoursText by rememberSaveable(formKey) { mutableStateOf(start.hours ?: DEFAULT_MARK_HOURS) }
    val hours = GuardHours.parse(hoursText) ?: GuardHours.parse(DEFAULT_MARK_HOURS)!!
    val draft = MarkDraft(name, icon, letters.takeIf { useLetters }, color, hours.text.takeIf { withHours })
    val problem = draft.problem(marks, editingId = mark?.id)
    val preview = draft.toMark(mark?.id ?: "preview", 0)
    NoteDialog(
        onDismissRequest = onBack,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                MarkBadge(preview, size = 28.dp, modifier = Modifier.testTag("mark_form_preview"))
                Text(stringResource(if (mark == null) R.string.mark_new else R.string.a11y_edit_mark))
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(MarkDraft.MAX_NAME) }, singleLine = true,
                    label = { Text(stringResource(R.string.mark_name)) }, placeholder = { Text(stringResource(R.string.mark_overtime)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().testTag("mark_form_name")
                )
                FormLabel(stringResource(R.string.mark_badge))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    FilterChip(selected = !useLetters, onClick = { useLetters = false }, label = { Text(stringResource(R.string.mark_icon)) },
                        modifier = Modifier.testTag("mark_form_mode_icon"))
                    FilterChip(selected = useLetters, onClick = { useLetters = true }, label = { Text(stringResource(R.string.mark_letters)) },
                        modifier = Modifier.testTag("mark_form_mode_letters"))
                }
                if (useLetters) {
                    OutlinedTextField(
                        value = letters, onValueChange = { letters = it.take(MarkDraft.MAX_LETTERS) }, singleLine = true,
                        label = { Text(stringResource(R.string.mark_letters_hint)) }, placeholder = { Text(stringResource(R.string.mark_overtime_letters)) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.fillMaxWidth().testTag("mark_form_letters")
                    )
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        MarkIcons.all.forEach { option ->
                            ChoiceCircle(selected = option.key == icon, label = stringResource(option.labelRes), tag = "mark_icon_${option.key}",
                                onClick = { icon = option.key }) {
                                MarkBadge(preview.copy(icon = option.key, letters = null), size = 32.dp)
                            }
                        }
                    }
                }
                FormLabel(stringResource(R.string.mark_color))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    MarkPalette.colors.forEach { option ->
                        ChoiceCircle(selected = option.key == color, label = stringResource(option.labelRes), tag = "mark_color_${option.key}",
                            onClick = { color = option.key }) {
                            Box(Modifier.size(32.dp).clip(CircleShape).background(option.badge), contentAlignment = Alignment.Center) {
                                if (option.key == color) {
                                    Icon(painterResource(R.drawable.symbol_check), contentDescription = null,
                                        tint = option.glyph, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
                val withDefaultHours = stringResource(R.string.a11y_with_default_hours)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.mark_default_hours), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = withHours, onCheckedChange = { withHours = it },
                        modifier = Modifier.testTag("mark_form_hours_switch").semantics { contentDescription = withDefaultHours })
                }
                if (withHours) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        TimeButton(hours.start, "mark_form_start") { pickTime(hours.start) { hoursText = hours.copy(start = it).text } }
                        Text("–", color = colors.onSurfaceVariant)
                        TimeButton(hours.end, "mark_form_end") { pickTime(hours.end) { hoursText = hours.copy(end = it).text } }
                    }
                    if (hours.end < hours.start) {
                        Text(stringResource(R.string.mark_ends_next_day), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                Text(
                    stringResource(if (mark == null) R.string.mark_hours_hint_new else R.string.mark_hours_hint_edit),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant
                )
                // Sin nombre basta con no dejar guardar; los demás motivos se explican.
                if (problem != null && name.isNotBlank()) {
                    Text(problem.resolve(LocalResources.current), color = colors.error, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("mark_form_problem"))
                }
            }
        },
        leadingAction = if (mark == null) null else { {
            TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                modifier = Modifier.testTag("mark_form_delete")) { Text(stringResource(R.string.delete)) }
        } },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }, enabled = problem == null && draft != mark?.draft,
                modifier = Modifier.testTag("mark_form_save")) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onBack) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
private fun FormLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { heading() })
}

/** Opción redonda de 48 dp con aro cuando está elegida. */
@Composable
private fun ChoiceCircle(selected: Boolean, label: String, tag: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val ring = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0f)
    Box(
        Modifier.size(48.dp).clip(CircleShape).border(2.dp, ring, CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }.testTag(tag),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun DeleteMarkConfirm(mark: Mark, uses: Int, onConfirm: () -> Unit, onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    NoteDialog(
        onDismissRequest = onBack,
        title = { Text(stringResource(R.string.mark_delete_title, mark.name)) },
        text = {
            Text(
                if (uses == 0) stringResource(R.string.mark_delete_no_uses)
                else pluralStringResource(R.plurals.mark_delete_uses, uses, uses, LocalMarkCatalog.current.deletedName),
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                modifier = Modifier.testTag("mark_delete_message")
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                modifier = Modifier.testTag("mark_delete_confirm")) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = onBack) { Text(stringResource(R.string.cancel)) } }
    )
}

/** El primer color de la paleta que ninguna marca usa; si están todos, el verde. */
private fun firstFreeColor(marks: List<Mark>): String =
    MarkPalette.colors.firstOrNull { option -> marks.none { it.color == option.key } }?.key ?: "green"

// Punto de partida al activar el horario de una marca que no tiene uno.
private val DEFAULT_MARK_HOURS = GuardHours(LocalTime.of(8, 0), LocalTime.of(16, 0)).text
