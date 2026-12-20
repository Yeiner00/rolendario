package io.github.yeiner00.rolendario.ui.screens

import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.yeiner00.rolendario.ui.theme.popupBorder
import io.github.yeiner00.rolendario.ui.theme.popupContainerColor
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import io.github.yeiner00.rolendario.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.ui.theme.morphingChipShapes
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.repository.DayNoteRepository
import io.github.yeiner00.rolendario.ui.anim.DialogFade
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.viewmodel.NoteSaveState
import io.github.yeiner00.rolendario.data.entity.Alert
import io.github.yeiner00.rolendario.data.entity.encoded
import io.github.yeiner00.rolendario.data.entity.fixedTimes
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role

/** Fecha corta del título del editor: 30/11/26. */

@Composable
internal fun DayNoteEditor(
    date: LocalDate,
    id: String?,
    initialText: String,
    initialTime: String?,
    state: NoteSaveState,
    onSave: (String, AlertSelection, Boolean) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    today: LocalDate = LocalDate.now(),
    initialYearly: Boolean = false,
    initialAlerts: String? = null,
    pickTime: TimePicker? = null
) {
    val resources = LocalResources.current
    var text by rememberSaveable(date, id) { mutableStateOf(initialText) }
    var day by rememberSaveable(date, id) { mutableStateOf(date) }
    val initial = remember(initialAlerts, initialTime) {
        initialAlerts?.let { Alert.decode(it).fixedTimes(null).encoded() } ?: initialTime?.let { "0@$it" }
    }
    var raw by rememberSaveable(date, id) { mutableStateOf(initial) }
    val rules = remember(raw) { Alert.decode(raw) }
    var yearly by rememberSaveable(date, id) { mutableStateOf(initialYearly) }
    val canRemind = day >= today || initialYearly
    val hasReminder = canRemind && rules.isNotEmpty()
    var localError by rememberSaveable(date, id) { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable(date, id) { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable(date, id) { mutableStateOf(false) }
    val busy = state == NoteSaveState.Saving
    val appearance = LocalCalendarAppearance.current
    val repeats = hasReminder && yearly
    val preserve = day == date && raw == initial && repeats == initialYearly
    val selected = if (canRemind || preserve) rules else emptyList()
    val future = remember(day, rules) {
        val now = LocalDateTime.now()
        rules.any { it.at(day, null) > now }
    }
    val submit = rememberAlertSubmit(hasReminder && (future || repeats),
        !hasReminder || preserve || future || (repeats && initialYearly), { localError = it }) {
        onSave(text, AlertSelection(day, selected), repeats)
    }
    fun update(next: List<Alert>) {
        raw = next.encoded()
        if (next.isEmpty()) yearly = false else if (day < today) yearly = true
        localError = null
    }
    fun dismiss() {
        if (busy) return
        if (text != initialText || !preserve) confirmDiscard = true
        else onDismiss()
    }

    NoteDialog(
        onDismissRequest = { dismiss() },
        // Un solo título para crear y editar; la fecha corta va en la misma línea.
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Text(stringResource(R.string.entry_note), Modifier.weight(1f, fill = false).align(Alignment.CenterVertically))
                EntryDate(day, !busy) { day = it; localError = null }
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text, onValueChange = { if (it.length <= DayNoteRepository.MAX_TEXT_LENGTH) text = it },
                    label = { Text(stringResource(R.string.note_text_label)) },
                    minLines = 3, maxLines = 7, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().testTag("note_text")
                )
                if (canRemind) {
                    // Una nota anual conserva su fecha de origen. Editar los avisos de la próxima repetición.
                    val event = if (day < today && initialYearly) {
                        val anniversary = java.time.MonthDay.from(day)
                        anniversary.atYear(today.year).takeUnless { it < today } ?: anniversary.atYear(today.year + 1)
                    } else day
                    AlertControls(rules, busy, pickTime, event, change = ::update)
                }
                if (hasReminder) {
                    val chipColors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = appearance.add,
                        selectedLabelColor = appearance.onAdd
                    )
                    FilterChip(
                        shapes = morphingChipShapes(),
                        selected = yearly, enabled = !busy,
                        onClick = {
                            localError = null
                            // Un anual cuya fecha ya pasó solo existe como anual: sin repetición vuelve a nota.
                            if (yearly && day < today) update(emptyList()) else yearly = !yearly
                        },
                        label = { Text(stringResource(R.string.note_yearly)) },
                        colors = chipColors,
                        modifier = Modifier.testTag("note_yearly")
                    )
                }
                val error = localError ?: (state as? NoteSaveState.Error)?.message?.resolve(resources)
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("note_error"))
            }
        },
        // Eliminar · Cancelar · Guardar juntos a la derecha; Eliminar queda lejos de Guardar.
        leadingAction = if (id == null) null else { {
            TextButton(onClick = { confirmDelete = true }, enabled = !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("note_delete")) { Text(stringResource(R.string.delete)) }
        } },
        confirmButton = {
            TextButton(enabled = !busy && text.isNotBlank(), onClick = submit,
                modifier = Modifier.testTag("note_save")) { Text(stringResource(if (busy) R.string.saving else R.string.save)) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = { dismiss() }) { Text(stringResource(R.string.cancel)) } }
    )
    if (confirmDelete) NoteDialog(
        onDismissRequest = { if (!busy) confirmDelete = false },
        title = { Text(stringResource(R.string.note_delete_title)) },
        text = { Text(stringResource(R.string.note_delete_text)) },
        confirmButton = { TextButton(enabled = !busy, onClick = { confirmDelete = false; onDelete() },
            modifier = Modifier.testTag("note_delete_confirm")) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(enabled = !busy, onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } }
    )
    if (confirmDiscard) NoteDialog(
        onDismissRequest = { confirmDiscard = false },
        title = { Text(stringResource(R.string.discard_title)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.discard)) } },
        dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.keep_editing)) } }
    )
}

@Composable
internal fun NoteDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
    text: @Composable () -> Unit = {},
    leadingAction: (@Composable () -> Unit)? = null
) {
    val windowSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val dialogWidth = with(density) { windowSize.width.toDp() - 32.dp }.coerceIn(0.dp, 560.dp)
    val maxHeight = with(density) { windowSize.height.toDp() } * 0.85f
    Dialog(onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        DialogFade()
        Surface(shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.width(dialogWidth).heightIn(max = maxHeight),
            color = popupContainerColor(), border = popupBorder()) {
            // Relleno y título iguales a AlertDialog (Ajustes y Temas).
            Column(Modifier.padding(Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
                ProvideTextStyle(MaterialTheme.typography.headlineSmall) { title() }
                Box(Modifier.weight(1f, fill = false)) { text() }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically) {
                    leadingAction?.invoke()
                    dismissButton()
                    confirmButton()
                }
            }
        }
    }
}

internal fun LazyListScope.dayNotesStatus(error: Boolean, onRetry: () -> Unit) {
    // Mensaje y acción separados: el texto dice qué pasó y el botón, con ícono, cómo
    // seguir. En onSurface: el primary del tema crema no llega a 4.5:1 sobre el panel.
    if (error) {
        item(key = "notes_error", contentType = "status") {
            Row(Modifier.fillMaxWidth().testTag("notes_error"), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.notes_load_error), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                TextButton(onClick = onRetry,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                    Icon(painterResource(R.drawable.symbol_refresh), contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.retry))
                }
            }
        }
    }
}

@Composable
internal fun DayEntryCard(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalCalendarAppearance.current
    val noteBackground = if (appearance.flatSurfaces) colors.surface
        else colors.onSurface.copy(alpha = if (appearance.isDark) 0.08f else 0.04f)
    val shape = RoundedCornerShape(8.dp)
    Card(shape = shape,
        colors = CardDefaults.cardColors(containerColor = noteBackground, contentColor = colors.onSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth().clip(shape).then(modifier),
        content = content)
}

@Composable
internal fun dayNoteModifier(note: DayNote, onEdit: (DayNote) -> Unit): Modifier {
    // clickable propio en vez de Card(onClick): TalkBack anuncia qué hace el toque
    // ("doble toque para editar marca") en lugar de un "activar" genérico.
    val clickLabel = stringResource(if (note.isMark) R.string.a11y_edit_mark else R.string.a11y_edit_note)
    return Modifier
        .clickable(onClickLabel = clickLabel, role = Role.Button) { onEdit(note) }
        .testTag("note_${note.id}")
}

/** Marcas primero, en el orden del catálogo, y después los apuntes en el orden en que se escribieron. */
internal fun dayEntryOrder(notes: List<DayNote>, catalog: MarkCatalog): List<DayNote> {
    val (marks, rest) = notes.partition { it.isMark }
    return catalog.sorted(marks) { it.markId!! } + rest
}

/**
 * Contenido de una tarjeta de apunte o marca, igual en el panel del día y en la lista:
 * la figura de color junto al texto (la de la marca, nota o campana) y debajo el horario o el aviso.
 * Una sola figura por fila: ya dice qué es, y el texto dice el resto.
 * Sin círculo: la tarjeta tiene un fondo fijo y la figura sola contrasta; en la celda,
 * cuyo fondo cambia, sí va dentro de su insignia.
 * [header] es la línea de fecha de la lista; el panel no la usa.
 */
@Composable
internal fun DayEntryContent(note: DayNote, modifier: Modifier = Modifier, maxTextLines: Int = Int.MAX_VALUE,
                             showDetail: Boolean = true,
                             header: (@Composable () -> Unit)? = null) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val catalog = LocalMarkCatalog.current
    val markId = note.markId
    val reminder = note.reminderTime
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        header?.invoke()
        // La figura se centra en la primera línea del texto, no en todo el bloque:
        // en un apunte de dos líneas queda junto al inicio.
        val lineHeight = with(LocalDensity.current) { MaterialTheme.typography.bodyMedium.lineHeight.toDp() }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.height(lineHeight).testTag("entry_glyph"), contentAlignment = Alignment.Center) {
                // Una marca con aviso lleva solo su figura: la hora del aviso va en el detalle.
                if (markId != null) MarkGlyph(catalog[markId])
                else NoteGlyph(reminder != null && !note.delivered)
            }
            // Una marca con detalle se lee de corrido: "Capacitación · Primeros auxilios".
            val title = markId?.let { listOfNotNull(catalog.nameOf(it), note.markDetail).joinToString(" · ") } ?: note.text
            Text(title, style = MaterialTheme.typography.bodyMedium,
                maxLines = maxTextLines, overflow = TextOverflow.Ellipsis)
        }
        val detail = dayEntryDetail(note)
        if (showDetail && detail != null) Text(detail, style = MaterialTheme.typography.labelSmall, color = muted)
    }
}

/**
 * Una cosa del día como la muestra su tarjeta, igual a media altura y abierta: la figura, el nombre
 * (o el apunte) y al lado, más tenue, su horario, detalle o aviso. Lo que no cabe en el alto que
 * le dan termina en "…".
 */
@Composable
internal fun DayEntryGlance(note: DayNote, modifier: Modifier = Modifier) {
    val catalog = LocalMarkCatalog.current
    val markId = note.markId
    val lineHeight = with(LocalDensity.current) { MaterialTheme.typography.bodyMedium.lineHeight.toDp() }
    val detail = listOfNotNull(dayEntryDetail(note), note.markDetail).joinToString(" · ").ifEmpty { null }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.height(lineHeight).testTag("entry_glyph"), contentAlignment = Alignment.Center) {
            if (markId != null) MarkGlyph(catalog[markId])
            else NoteGlyph(note.reminderTime != null && !note.delivered)
        }
        GlanceText(markId?.let { catalog.nameOf(it) } ?: note.text, detail)
    }
}

/** El título y, tras un espacio, el detalle más pequeño y tenue: un solo párrafo que se corta con "…". */
@Composable
private fun GlanceText(title: String, detail: String?) {
    val small = MaterialTheme.typography.labelSmall.toSpanStyle().copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val text = remember(title, detail, small) {
        buildAnnotatedString {
            append(title)
            if (detail != null) { append('\u2002'); withStyle(small) { append(detail) } }
        }
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, overflow = TextOverflow.Ellipsis)
}

/** El horario de la marca, el aviso o los dos: lo que va debajo del título en la lista. */
@Composable
private fun dayEntryDetail(note: DayNote): String? {
    val markId = note.markId
    val reminder = note.reminderTime
    return when {
        note.alarmDate != null || (markId != null && reminder != null) -> {
            val hour = displayTime(LocalTime.parse(reminder), LocalUse24Hour.current)
            val day = LocalDate.parse(note.alarmDate ?: note.date)
                .format(appDateFormat(stringResource(R.string.date_short_pattern)))
            listOfNotNull(displayHours(note.markHoursText, LocalUse24Hour.current),
                reminderDetail(LocalResources.current, note, "$day · $hour")).joinToString(" · ")
        }
        markId != null -> displayHours(note.markHoursText, LocalUse24Hour.current)
        reminder != null -> reminderDetail(LocalResources.current, note, displayTime(LocalTime.parse(reminder), LocalUse24Hour.current))
        else -> null
    }
}

/**
 * Nota adhesiva o campana junto al texto. Decorativa para TalkBack: el texto ya dice
 * qué es y el detalle "Aviso · 08:00".
 */
@Composable
private fun NoteGlyph(reminder: Boolean) {
    val dark = LocalCalendarAppearance.current.isDark
    Icon(painterResource(if (reminder) R.drawable.symbol_notifications else R.drawable.symbol_sticky_note),
        contentDescription = null, tint = noteGlyphColor(reminder, dark), modifier = Modifier.size(16.dp))
}

/**
 * Colores fijos del apunte, no del tema: el significado no cambia con el tema. En oscuro son
 * tonos claros; en claro, los mismos de las insignias de la celda. Superan 3:1 con la tarjeta.
 */
internal fun noteGlyphColor(reminder: Boolean, dark: Boolean): Color = when {
    reminder -> if (dark) Color(0xFFE0B84F) else Color(0xFFA86F00)
    else -> if (dark) Color(0xFFB48CF0) else Color(0xFF6A3FB5)
}

internal fun reminderDetail(resources: Resources, note: DayNote, reminder: String): String = resources.getString(when {
    note.repeatYearly -> R.string.reminder_detail_yearly
    note.delivered -> R.string.reminder_detail_sent
    else -> R.string.reminder_detail
}, reminder)
