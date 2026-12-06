package io.github.yeiner00.rolendario.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.Spacing
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.TextStyle

/** Un apunte con su fecha ya interpretada, listo para mostrar y filtrar. */
internal data class NoteEntry(val note: DayNote, val date: LocalDate, val searchKey: String)

internal data class NoteSections(val upcoming: List<NoteEntry>, val past: List<NoteEntry>) {
    val isEmpty get() = upcoming.isEmpty() && past.isEmpty()
}

/** Filtros de la lista: todo, o solo un tipo de apunte. */
internal enum class NoteFilter(val label: String) {
    ALL("Todo"), NOTES("Apuntes"), REMINDERS("Recordar"), GUARDS("Guardias");

    fun matches(note: DayNote): Boolean = when (this) {
        ALL -> true
        NOTES -> note.guardShift == null
        REMINDERS -> note.reminderTime != null
        GUARDS -> note.guardShift != null
    }
}

/** Texto que se busca: la guardia se encuentra por su nombre ("guardia noche"). */
internal fun searchKeyOf(note: DayNote): String =
    normalizeForSearch(note.guardShift?.let { "${it.label} ${note.guardHoursText}" } ?: note.text)

/** Minúsculas y sin tildes: "reunion" encuentra "Reunión". */
internal fun normalizeForSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase(localeCR)

/**
 * Próximos (hoy en adelante, del más cercano al más lejano) y anteriores (del más
 * reciente al más antiguo): lo pendiente queda arriba sin perder lo ya pasado.
 */
internal fun noteSections(entries: List<NoteEntry>, today: LocalDate, query: String, filter: NoteFilter = NoteFilter.ALL): NoteSections {
    val terms = normalizeForSearch(query).split(' ').filter { it.isNotBlank() }
    val matching = entries.filter { entry -> filter.matches(entry.note) && terms.all { it in entry.searchKey } }
    val (upcoming, past) = matching.partition { !it.date.isBefore(today) }
    return NoteSections(
        upcoming = upcoming.sortedBy { it.date },
        past = past.sortedByDescending { it.date }
    )
}

/** "Jue 3 dic 2026": corto, sin los puntos de las abreviaturas. */
private fun noteDateLabel(date: LocalDate): String {
    fun short(text: String) = text.replace(".", "").replaceFirstChar { it.titlecase(localeCR) }
    val day = short(date.dayOfWeek.getDisplayName(TextStyle.SHORT, localeCR))
    val month = date.month.getDisplayName(TextStyle.SHORT, localeCR).replace(".", "")
    return "$day ${date.dayOfMonth} $month ${date.year}"
}

/**
 * Lista de todos los apuntes del calendario para repasar pendientes o encontrar
 * uno por su texto. Al tocar un apunte se abre su día en el calendario.
 */
@Composable
internal fun NotesListDialog(
    notes: List<DayNote>?,
    today: LocalDate,
    onOpenDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(NoteFilter.ALL) }
    val entries = remember(notes, today) {
        notes.orEmpty().mapNotNull { note ->
            runCatching { listedDate(note, today) }.getOrNull()?.let { NoteEntry(note, it, searchKeyOf(note)) }
        }
    }
    val sections = remember(entries, today, query, filter) { noteSections(entries, today, query, filter) }
    // Cuántos hay de cada tipo, para contar guardias sin sumar a mano.
    val counts = remember(entries) { NoteFilter.entries.associateWith { f -> entries.count { f.matches(it.note) } } }

    NoteDialog(
        onDismissRequest = onDismiss,
        title = {
            // El total va en el filtro «Todo», junto a los demás contadores.
            Text("Apuntes")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                when {
                    notes == null -> Unit
                    entries.isEmpty() -> Text(
                        "Aún no hay apuntes. Toca + en un día para agregar un apunte o una guardia.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("notes_list_empty")
                    )
                    else -> {
                        OutlinedTextField(
                            value = query, onValueChange = { query = it },
                            placeholder = { Text("Buscar") },
                            leadingIcon = { Icon(painterResource(R.drawable.symbol_search), contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth().testTag("notes_list_search")
                        )
                        // Solo aparecen los filtros con apuntes; con un solo tipo no hacen falta.
                        val available = NoteFilter.entries.filter { it == NoteFilter.ALL || counts.getValue(it) > 0 }
                        // Si no caben en una fila (letra o pantalla más grande), bajan a la siguiente.
                        if (available.size > 2) FlowRow(
                            Modifier.fillMaxWidth().testTag("notes_list_filters"),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s)
                        ) {
                            available.forEach { option ->
                                // Sin íconos: nombres cortos y contador, los cuatro caben en una fila.
                                FilterChip(
                                    selected = filter == option,
                                    onClick = { filter = option },
                                    label = { Text("${option.label} ${counts.getValue(option)}") },
                                    modifier = Modifier.testTag("notes_filter_${option.name.lowercase()}")
                                )
                            }
                        }
                        if (sections.isEmpty) Text(if (query.isBlank()) "No hay apuntes de este tipo." else "Ningún apunte coincide con la búsqueda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).testTag("notes_list"),
                            verticalArrangement = Arrangement.spacedBy(Spacing.s)
                        ) {
                            noteSection("Próximos", sections.upcoming, today, onOpenDate)
                            noteSection("Anteriores", sections.past, today, onOpenDate)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("notes_list_close")) { Text("Cerrar") } },
        dismissButton = {}
    )
}

private fun androidx.compose.foundation.lazy.LazyListScope.noteSection(
    title: String,
    entries: List<NoteEntry>,
    today: LocalDate,
    onOpenDate: (LocalDate) -> Unit
) {
    if (entries.isEmpty()) return
    item(key = "header_$title", contentType = "header") {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = Spacing.xs).semantics { heading() })
    }
    items(entries, key = { "entry_${it.note.id}" }, contentType = { "entry" }) { entry ->
        NoteListItem(entry, today, onOpenDate)
    }
}

@Composable
private fun NoteListItem(entry: NoteEntry, today: LocalDate, onOpenDate: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalCalendarAppearance.current
    val muted = colors.onSurfaceVariant
    val note = entry.note
    val dateLabel = remember(entry.date) { noteDateLabel(entry.date) }
    val relative = remember(entry.date, today) { relativeDayLabel(entry.date, today) ?: "Hoy" }
    Card(
        onClick = { onOpenDate(entry.date) },
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.onSurface.copy(alpha = if (appearance.isDark) 0.06f else 0.04f),
            contentColor = colors.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth().testTag("notes_list_${note.id}")
    ) {
        // Misma tarjeta que el panel del día, con la fecha arriba.
        DayEntryContent(note, Modifier.padding(horizontal = Spacing.m, vertical = 10.dp), maxTextLines = 2) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dateLabel, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text(relative, style = MaterialTheme.typography.labelSmall, color = muted)
            }
        }
    }
}

/** Un anual se lista en su próxima fecha (hoy incluido); el resto, en la suya. */
internal fun listedDate(note: DayNote, today: LocalDate): LocalDate {
    val origin = LocalDate.parse(note.date)
    if (!note.isYearlyReminder || !origin.isBefore(today)) return origin
    val thisYear = note.occurrenceIn(today.year)
    return if (thisYear.isBefore(today)) note.occurrenceIn(today.year + 1) else thisYear
}
