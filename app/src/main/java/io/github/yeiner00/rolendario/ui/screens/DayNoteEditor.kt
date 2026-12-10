package io.github.yeiner00.rolendario.ui.screens

import io.github.yeiner00.rolendario.ui.theme.popupBorder
import io.github.yeiner00.rolendario.ui.theme.popupContainerColor
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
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
import io.github.yeiner00.rolendario.notifications.DayNoteReminders
import io.github.yeiner00.rolendario.ui.anim.DialogFade
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.viewmodel.NoteSaveState
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role

/** Fecha corta del título del editor: 30/11/26. */
private val ShortDate = DateTimeFormatter.ofPattern("dd/MM/yy", localeCR)

@Composable
internal fun DayNoteEditor(
    date: LocalDate,
    id: String?,
    initialText: String,
    initialTime: String?,
    state: NoteSaveState,
    onSave: (String, LocalTime?, Boolean) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    today: LocalDate = LocalDate.now(),
    initialYearly: Boolean = false,
    pickTime: TimePicker = rememberAppTimePicker()
) {
    val context = LocalContext.current
    var text by rememberSaveable(date, id) { mutableStateOf(initialText) }
    val initialYearlyReminder = initialYearly && initialTime != null
    // Un aviso único ya vencido no se edita: se conserva como registro al guardar.
    val expiredTime = remember(date, id, initialTime, initialYearlyReminder, today) {
        initialTime?.takeIf {
            !initialYearlyReminder && (date.isBefore(today) || !LocalDateTime.of(date, LocalTime.parse(it)).isAfter(LocalDateTime.now()))
        }
    }
    val initialReminder = initialTime != null && expiredTime == null
    var reminder by rememberSaveable(date, id) { mutableStateOf(initialReminder) }
    var yearly by rememberSaveable(date, id) { mutableStateOf(initialYearlyReminder) }
    // Días pasados no muestran avisos, salvo un anual: vuelve a sonar el próximo año.
    val canRemind = !date.isBefore(today) || initialYearlyReminder
    val hasReminder = canRemind && reminder
    var time by rememberSaveable(date, id) { mutableStateOf(initialTime ?: "08:00") }
    var localError by rememberSaveable(date, id) { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable(date, id) { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable(date, id) { mutableStateOf(false) }
    val busy = state == NoteSaveState.Saving
    val scheduler = remember(context) { DayNoteReminders(context) }
    val appearance = LocalCalendarAppearance.current

    val repeats = hasReminder && yearly
    // Un anual que ya existía puede tener su primera fecha en el pasado.
    fun timeAccepted() = (repeats && initialYearlyReminder) ||
        LocalDateTime.of(date, LocalTime.parse(time)).isAfter(LocalDateTime.now())
    fun submit() {
        val selectedTime = if (hasReminder) LocalTime.parse(time) else expiredTime?.let(LocalTime::parse)
        if (hasReminder && !timeAccepted()) {
            localError = "Elige una hora futura para el aviso."
        } else if (hasReminder && !scheduler.notificationsEnabled()) {
            localError = "Las notificaciones están desactivadas. Habilítalas en los ajustes del teléfono o desactiva «Recordar» para guardar solo la nota."
        } else {
            localError = null
            onSave(text, selectedTime, repeats)
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) submit()
        else localError = "No se autorizó el aviso. Puedes activar las notificaciones en los ajustes del teléfono o guardar solo la nota desactivando «Recordar»."
    }
    // Solo cambia algo si se confirma una hora.
    fun chooseTime(onPicked: (String) -> Unit) = pickTime(LocalTime.parse(time)) { picked ->
        onPicked(picked.toString()); localError = null
    }
    fun dismiss() {
        if (busy) return
        if (text != initialText || hasReminder != initialReminder || (hasReminder && time != initialTime) ||
            repeats != initialYearlyReminder) confirmDiscard = true
        else onDismiss()
    }

    NoteDialog(
        onDismissRequest = { dismiss() },
        // Un solo título para crear y editar; la fecha corta va en la misma línea.
        title = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                Text("Apunte", Modifier.weight(1f, fill = false).alignByBaseline())
                Text(date.format(ShortDate), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.alignByBaseline().testTag("note_date"))
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text, onValueChange = { if (it.length <= DayNoteRepository.MAX_TEXT_LENGTH) text = it },
                    label = { Text("Agregar") },
                    minLines = 3, maxLines = 7, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().testTag("note_text")
                )
                // Desde hoy en adelante: Recordar elige la hora y convierte la nota en
                // recordatorio; apagarlo la devuelve a nota. En días pasados no aparece.
                if (canRemind) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    // Activo usa el mismo acento que el botón +.
                    val chipColors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = appearance.add,
                        selectedLabelColor = appearance.onAdd,
                        selectedLeadingIconColor = appearance.onAdd
                    )
                    FilterChip(
                        shapes = morphingChipShapes(),
                        selected = hasReminder, enabled = !busy,
                        onClick = {
                            localError = null
                            if (hasReminder) { reminder = false; yearly = false }
                            // En un anual de fecha pasada, el aviso solo puede volver como anual.
                            else chooseTime { picked -> time = picked; reminder = true; if (date.isBefore(today)) yearly = true }
                        },
                        label = { Text("Recordar") },
                        leadingIcon = { Icon(painterResource(R.drawable.symbol_notifications), contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize)) },
                        colors = chipColors,
                        modifier = Modifier.testTag("note_reminder")
                    )
                    if (hasReminder) AssistChip(
                        onClick = { chooseTime { picked -> time = picked } },
                        enabled = !busy,
                        label = { Text("Hora: $time") },
                        modifier = Modifier.testTag("note_time")
                    )
                    if (hasReminder) FilterChip(
                        shapes = morphingChipShapes(),
                        selected = yearly, enabled = !busy,
                        onClick = {
                            localError = null
                            // Un anual cuya fecha ya pasó solo existe como anual: sin repetición vuelve a nota.
                            if (yearly && date.isBefore(today)) reminder = false
                            yearly = !yearly
                        },
                        label = { Text("Cada año") },
                        colors = chipColors,
                        modifier = Modifier.testTag("note_yearly")
                    )
                }
                if (hasReminder) Text("Android puede retrasar el aviso según el ahorro de batería.", style = MaterialTheme.typography.bodySmall)
                val error = localError ?: (state as? NoteSaveState.Error)?.message
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("note_error"))
            }
        },
        // Eliminar · Cancelar · Guardar juntos a la derecha; Eliminar queda lejos de Guardar.
        leadingAction = if (id == null) null else { {
            TextButton(onClick = { confirmDelete = true }, enabled = !busy,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("note_delete")) { Text("Eliminar") }
        } },
        confirmButton = {
            TextButton(enabled = !busy && text.isNotBlank(), onClick = {
                if (hasReminder && !timeAccepted()) {
                    localError = "Elige una hora futura para el aviso."
                } else if (hasReminder && Build.VERSION.SDK_INT >= 33 &&
                    androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    scheduler.ensureChannel()
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else submit()
            }, modifier = Modifier.testTag("note_save")) { Text(if (busy) "Guardando…" else "Guardar") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = { dismiss() }) { Text("Cancelar") } }
    )
    if (confirmDelete) NoteDialog(
        onDismissRequest = { if (!busy) confirmDelete = false },
        title = { Text("¿Eliminar este detalle?") },
        text = { Text("También se cancelará su aviso, si tiene uno.") },
        confirmButton = { TextButton(enabled = !busy, onClick = { confirmDelete = false; onDelete() },
            modifier = Modifier.testTag("note_delete_confirm")) { Text("Eliminar") } },
        dismissButton = { TextButton(enabled = !busy, onClick = { confirmDelete = false }) { Text("Cancelar") } }
    )
    if (confirmDiscard) NoteDialog(
        onDismissRequest = { confirmDiscard = false },
        title = { Text("¿Descartar los cambios?") },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Descartar") } },
        dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Seguir editando") } }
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

internal fun LazyListScope.dayNotesItems(
    notes: List<DayNote>, loading: Boolean, error: Boolean, onRetry: () -> Unit, onEdit: (DayNote) -> Unit,
    catalog: MarkCatalog = MarkCatalog()
) {
    when {
        // Mensaje y acción separados: el texto dice qué pasó y el botón, con ícono, cómo
        // seguir. En onSurface: el primary del tema crema no llega a 4.5:1 sobre el panel.
        error -> item(key = "notes_error", contentType = "status") {
            Row(Modifier.fillMaxWidth().testTag("notes_error"), verticalAlignment = Alignment.CenterVertically) {
                Text("No se pudieron cargar los apuntes.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                TextButton(onClick = onRetry,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)) {
                    Icon(painterResource(R.drawable.symbol_refresh), contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("Reintentar")
                }
            }
        }
        // Las marcas van primero, en el orden del catálogo: son lo que define el día.
        !loading -> items(dayEntryOrder(notes, catalog), key = { "note_${it.id}" }, contentType = { "note" }) { note -> DayNoteCard(note, onEdit) }
    }
}

@Composable
private fun DayNoteCard(note: DayNote, onEdit: (DayNote) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalCalendarAppearance.current
    val noteBackground = if (appearance.flatSurfaces) colors.surface
        else colors.onSurface.copy(alpha = if (appearance.isDark) 0.08f else 0.04f)
    val shape = RoundedCornerShape(8.dp)
    // clickable propio en vez de Card(onClick): TalkBack anuncia qué hace el toque
    // ("doble toque para editar marca") en lugar de un "activar" genérico.
    val clickLabel = if (note.isMark) "Editar marca" else "Editar apunte"
    Card(shape = shape,
        colors = CardDefaults.cardColors(containerColor = noteBackground, contentColor = colors.onSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth().clip(shape)
            .clickable(onClickLabel = clickLabel, role = Role.Button) { onEdit(note) }
            .testTag("note_${note.id}")) {
        // Misma tarjeta que la lista de apuntes, sin la línea de fecha: el panel ya la muestra.
        DayEntryContent(note, Modifier.padding(12.dp))
    }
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
                if (markId != null) MarkGlyph(catalog[markId]) else NoteGlyph(reminder != null)
            }
            // Una marca con detalle se lee de corrido: "Capacitación · Primeros auxilios".
            val title = markId?.let { listOfNotNull(catalog.nameOf(it), note.markDetail).joinToString(" · ") } ?: note.text
            Text(title, style = MaterialTheme.typography.bodyMedium,
                maxLines = maxTextLines, overflow = TextOverflow.Ellipsis)
        }
        val detail = when {
            markId != null -> note.markHoursText
            reminder != null -> reminderDetail(note, reminder)
            else -> null
        }
        if (detail != null) Text(detail, style = MaterialTheme.typography.labelSmall, color = muted)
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

internal fun reminderDetail(note: DayNote, reminder: String) = when {
    note.repeatYearly -> "Cada año · $reminder"
    note.delivered -> "Aviso enviado · $reminder"
    else -> "Aviso · $reminder"
}
