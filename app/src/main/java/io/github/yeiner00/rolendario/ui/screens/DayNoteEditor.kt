package io.github.yeiner00.rolendario.ui.screens

import android.Manifest
import android.app.TimePickerDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.repository.DayNoteRepository
import io.github.yeiner00.rolendario.notifications.DayNoteReminders
import io.github.yeiner00.rolendario.ui.anim.DialogFade
import io.github.yeiner00.rolendario.ui.anim.applyDialogFade
import io.github.yeiner00.rolendario.ui.anim.rememberReducedMotion
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.viewmodel.NoteSaveState
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
internal fun DayNoteEditor(
    date: LocalDate,
    id: String?,
    initialText: String,
    initialTime: String?,
    state: NoteSaveState,
    onSave: (String, LocalTime?) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    today: LocalDate = LocalDate.now()
) {
    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()
    var text by rememberSaveable(date, id) { mutableStateOf(initialText) }
    val initialReminder = remember(date, id, initialTime) {
        initialTime?.let { LocalDateTime.of(date, LocalTime.parse(it)).isAfter(LocalDateTime.now()) } == true
    }
    var reminder by rememberSaveable(date, id) { mutableStateOf(initialReminder) }
    val canRemind = !date.isBefore(today)
    val hasReminder = canRemind && reminder
    var time by rememberSaveable(date, id) { mutableStateOf(initialTime ?: "08:00") }
    var localError by rememberSaveable(date, id) { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable(date, id) { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable(date, id) { mutableStateOf(false) }
    val busy = state == NoteSaveState.Saving
    val scheduler = remember(context) { DayNoteReminders(context) }

    fun submit() {
        val selectedTime = if (hasReminder) LocalTime.parse(time) else null
        if (selectedTime != null && !LocalDateTime.of(date, selectedTime).isAfter(LocalDateTime.now())) {
            localError = "Elige una hora futura para el aviso."
        } else if (hasReminder && !scheduler.notificationsEnabled()) {
            localError = "Las notificaciones están desactivadas. Habilítalas en los ajustes del teléfono o desactiva «Avisarme» para guardar solo la nota."
        } else {
            localError = null
            onSave(text, selectedTime)
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) submit()
        else localError = "No se autorizó el aviso. Puedes activar las notificaciones en los ajustes del teléfono o guardar solo la nota desactivando «Avisarme»."
    }
    fun dismiss() {
        if (busy) return
        if (text != initialText || hasReminder != initialReminder || (hasReminder && time != initialTime)) confirmDiscard = true
        else onDismiss()
    }

    NoteDialog(
        onDismissRequest = { dismiss() },
        title = { Column {
            Text(if (id == null) "Agregar nota o recordatorio" else "Editar nota o recordatorio")
            Text(date.format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy", localeCR)),
                style = MaterialTheme.typography.bodyMedium)
        } },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text, onValueChange = { if (it.length <= DayNoteRepository.MAX_TEXT_LENGTH) text = it },
                    label = { Text("Escribe") },
                    minLines = 3, maxLines = 7, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().testTag("note_text")
                )
                if (canRemind) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Avisarme", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Switch(checked = hasReminder, enabled = !busy,
                            onCheckedChange = { reminder = it; localError = null }, modifier = Modifier.testTag("note_reminder"))
                    }
                }
                if (hasReminder) {
                    OutlinedButton(onClick = {
                        val current = LocalTime.parse(time)
                        TimePickerDialog(context, { _, hour, minute ->
                            time = LocalTime.of(hour, minute).toString(); localError = null
                        }, current.hour, current.minute, true).apply {
                            window?.applyDialogFade(reducedMotion)
                            show()
                        }
                    }, enabled = !busy, modifier = Modifier.testTag("note_time")) { Text("Hora: $time") }
                    Text("Android puede retrasar el aviso según el ahorro de batería.", style = MaterialTheme.typography.bodySmall)
                }
                val error = localError ?: (state as? NoteSaveState.Error)?.message
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("note_error"))
                if (id != null) TextButton(onClick = { confirmDelete = true }, enabled = !busy,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Eliminar detalle") }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && text.isNotBlank(), onClick = {
                if (hasReminder && !LocalDateTime.of(date, LocalTime.parse(time)).isAfter(LocalDateTime.now())) {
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
        confirmButton = { TextButton(enabled = !busy, onClick = { confirmDelete = false; onDelete() }) { Text("Eliminar") } },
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
private fun NoteDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
    text: @Composable () -> Unit = {}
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
            color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            // Relleno y título iguales a AlertDialog (Ajustes y Temas).
            Column(Modifier.padding(Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
                ProvideTextStyle(MaterialTheme.typography.headlineSmall) { title() }
                Box(Modifier.weight(1f, fill = false)) { text() }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically) {
                    dismissButton()
                    confirmButton()
                }
            }
        }
    }
}

internal fun LazyListScope.dayNotesItems(notes: List<DayNote>, loading: Boolean, error: Boolean, onRetry: () -> Unit, onEdit: (DayNote) -> Unit) {
    when {
        error -> item(key = "notes_error", contentType = "status") {
            TextButton(onClick = onRetry) { Text("No se pudieron cargar los detalles. Reintentar") }
        }
        !loading -> items(notes, key = { "note_${it.id}" }, contentType = { "note" }) { note -> DayNoteCard(note, onEdit) }
    }
}

@Composable
private fun DayNoteCard(note: DayNote, onEdit: (DayNote) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalCalendarAppearance.current
    val noteBackground = if (appearance.flatSurfaces) colors.surface
        else colors.onSurface.copy(alpha = if (appearance.isDark) 0.08f else 0.04f)
    Card(onClick = { onEdit(note) }, shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = noteBackground, contentColor = colors.onSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth().testTag("note_${note.id}")) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(note.text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
            note.reminderTime?.let { Text(if (note.delivered) "Aviso enviado · $it" else "Aviso · $it",
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant) }
        }
    }
}
