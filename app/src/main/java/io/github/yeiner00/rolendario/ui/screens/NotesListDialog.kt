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
import io.github.yeiner00.rolendario.ui.theme.morphingChipShapes
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.TextStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.stateDescription
import io.github.yeiner00.rolendario.ui.theme.popupContainerColor
import java.time.YearMonth

/** Un apunte con su fecha ya interpretada, listo para mostrar y filtrar. */
internal data class NoteEntry(val note: DayNote, val date: LocalDate, val searchKey: String)

internal data class NoteSections(val upcoming: List<NoteEntry>, val past: List<NoteEntry>) {
    val isEmpty get() = upcoming.isEmpty() && past.isEmpty()
}

/**
 * Filtros de la lista, los mismos dos tipos del menú +: apuntes (con o sin recordar; la
 * campana ya distingue los recordatorios) y guardias.
 */
internal enum class NoteFilter(val label: String) {
    ALL("Todo"), NOTES("Apuntes"), GUARDS("Guardias");

    fun matches(note: DayNote): Boolean = when (this) {
        ALL -> true
        NOTES -> !note.isMark
        // Hasta el resumen por marca (fase 4) el filtro se sigue llamando «Guardias», pero reúne todas las marcas.
        GUARDS -> note.isMark
    }
}

/** Texto que se busca: una marca se encuentra por su nombre y horario ("guardia noche"). */
internal fun searchKeyOf(note: DayNote, catalog: MarkCatalog = MarkCatalog()): String =
    normalizeForSearch(note.markId?.let { "${catalog.nameOf(it)} ${note.markHoursText.orEmpty()}" } ?: note.text)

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

/** "Jue 3": el mes y el año ya están en el encabezado del grupo. */
private fun noteDateLabel(date: LocalDate): String {
    val day = date.dayOfWeek.getDisplayName(TextStyle.SHORT, localeCR).replace(".", "")
        .replaceFirstChar { it.titlecase(localeCR) }
    return "$day ${date.dayOfMonth}"
}

/** "Diciembre 2026". */
internal fun monthHeaderLabel(month: YearMonth): String =
    month.month.getDisplayName(TextStyle.FULL_STANDALONE, localeCR).replaceFirstChar { it.titlecase(localeCR) } + " ${month.year}"

/**
 * Distancia en palabras: días hasta dos meses; después meses y luego años, para que
 * una entrada vieja no diga "Hace 412 días".
 */
internal fun listRelativeLabel(date: LocalDate, today: LocalDate): String {
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, date)
    if (kotlin.math.abs(days) < 60) return relativeDayLabel(date, today) ?: "Hoy"
    val months = kotlin.math.abs(java.time.temporal.ChronoUnit.MONTHS.between(today, date))
    val amount = if (months >= 12) (months / 12).let { if (it == 1L) "1 año" else "$it años" } else "$months meses"
    return if (days > 0) "En $amount" else "Hace $amount"
}

/** Filas de la bitácora ya agrupadas, en el orden en que se muestran. */
internal sealed interface BitacoraRow {
    val key: String
    data class Section(val title: String) : BitacoraRow { override val key get() = "header_$title" }
    /** [count] solo dentro de un año anterior desplegado. */
    data class Month(val section: String, val month: YearMonth, val count: Int?) : BitacoraRow {
        override val key get() = "month_${section}_$month"
    }
    data class Year(val year: Int, val count: Int, val expanded: Boolean) : BitacoraRow { override val key get() = "year_$year" }
    data class Item(val entry: NoteEntry) : BitacoraRow { override val key get() = "entry_${entry.note.id}" }
}

/**
 * Próximos y Anteriores agrupados por mes. En Anteriores, los años antes del actual
 * van plegados en una fila con su total, salvo los de [expandedYears] o si [expandAll]
 * (al buscar o filtrar, para no esconder coincidencias).
 */
internal fun bitacoraRows(sections: NoteSections, today: LocalDate, expandedYears: Set<Int>, expandAll: Boolean): List<BitacoraRow> =
    buildList {
        fun months(section: String, entries: List<NoteEntry>, counted: Boolean) {
            entries.groupBy { YearMonth.from(it.date) }.forEach { (month, items) ->
                add(BitacoraRow.Month(section, month, if (counted) items.size else null))
                items.forEach { add(BitacoraRow.Item(it)) }
            }
        }
        if (sections.upcoming.isNotEmpty()) {
            add(BitacoraRow.Section("Próximos"))
            months("up", sections.upcoming, counted = false)
        }
        if (sections.past.isNotEmpty()) {
            add(BitacoraRow.Section("Anteriores"))
            sections.past.groupBy { it.date.year }.forEach { (year, entries) ->
                if (year >= today.year) months("past", entries, counted = false)
                else {
                    val expanded = expandAll || year in expandedYears
                    add(BitacoraRow.Year(year, entries.size, expanded))
                    if (expanded) months("past", entries, counted = true)
                }
            }
        }
    }

/**
 * Bitácora: todos los apuntes y guardias del calendario, para repasar pendientes o
 * encontrar uno por su texto. Al tocar un apunte se abre su día en el calendario.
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
    // Años anteriores abiertos; se olvidan al cerrar la bitácora.
    var expandedYears by rememberSaveable { mutableStateOf(listOf<Int>()) }
    val catalog = LocalMarkCatalog.current
    val entries = remember(notes, today, catalog) {
        notes.orEmpty().mapNotNull { note ->
            runCatching { listedDate(note, today) }.getOrNull()?.let { NoteEntry(note, it, searchKeyOf(note, catalog)) }
        }
    }
    val sections = remember(entries, today, query, filter) { noteSections(entries, today, query, filter) }
    // Cuántos hay de cada tipo, para contar guardias sin sumar a mano.
    val counts = remember(entries) { NoteFilter.entries.associateWith { f -> entries.count { f.matches(it.note) } } }

    NoteDialog(
        onDismissRequest = onDismiss,
        title = {
            // Bitácora: el registro de apuntes y guardias. El total va en el filtro «Todo».
            Text("Bitácora")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                when {
                    notes == null -> Unit
                    entries.isEmpty() -> Text(
                        "La bitácora está vacía. Toca + en un día para agregar un apunte o una guardia.",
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
                        // Caben en una fila; con letra o pantalla más grande bajan a la siguiente.
                        if (available.size > 2) FlowRow(
                            Modifier.fillMaxWidth().testTag("notes_list_filters"),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s)
                        ) {
                            available.forEach { option ->
                                // Sin íconos: nombres cortos y contador, los cuatro caben en una fila.
                                FilterChip(
                                    shapes = morphingChipShapes(),
                                    selected = filter == option,
                                    onClick = { filter = option },
                                    label = { Text("${option.label} ${counts.getValue(option)}") },
                                    modifier = Modifier.testTag("notes_filter_${option.name.lowercase()}")
                                )
                            }
                        }
                        if (sections.isEmpty) Text(if (query.isBlank()) "No hay nada de este tipo." else "Nada coincide con la búsqueda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).testTag("notes_list"),
                            verticalArrangement = Arrangement.spacedBy(Spacing.s)
                        ) {
                            bitacoraRows(sections, today, expandedYears.toSet(),
                                expandAll = query.isNotBlank() || filter != NoteFilter.ALL).forEach { row ->
                                bitacoraRow(row, today, onOpenDate) { year ->
                                    expandedYears = if (year in expandedYears) expandedYears - year else expandedYears + year
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("notes_list_close")) { Text("Cerrar") } },
        dismissButton = {}
    )
}

private fun LazyListScope.bitacoraRow(
    row: BitacoraRow,
    today: LocalDate,
    onOpenDate: (LocalDate) -> Unit,
    onToggleYear: (Int) -> Unit
) {
    when (row) {
        is BitacoraRow.Section -> item(key = row.key, contentType = "header") {
            Text(row.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = Spacing.xs).semantics { heading() })
        }
        // El mes queda fijo arriba mientras se recorren sus tarjetas.
        is BitacoraRow.Month -> stickyHeader(key = row.key, contentType = "month") {
            Row(Modifier.fillMaxWidth().background(popupContainerColor()).padding(vertical = 4.dp)
                .testTag(row.key).semantics { heading() }) {
                Text(monthHeaderLabel(row.month), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                row.count?.let {
                    Text(it.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        is BitacoraRow.Year -> item(key = row.key, contentType = "year") { YearRow(row) { onToggleYear(row.year) } }
        is BitacoraRow.Item -> item(key = row.key, contentType = "entry") { NoteListItem(row.entry, today, onOpenDate) }
    }
}

/** Un año anterior plegado: "2025 · 48". Al tocarlo se abren sus meses. */
@Composable
private fun YearRow(row: BitacoraRow.Year, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalCalendarAppearance.current
    Card(
        onClick = onToggle,
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.onSurface.copy(alpha = if (appearance.isDark) 0.04f else 0.03f),
            contentColor = colors.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth().testTag(row.key).semantics {
            stateDescription = if (row.expanded) "Desplegado" else "Plegado"
        }
    ) {
        Row(Modifier.padding(horizontal = Spacing.m, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(row.year.toString(), style = MaterialTheme.typography.titleSmall)
            Text("· ${row.count}", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f))
            Icon(painterResource(R.drawable.symbol_keyboard_arrow_right), contentDescription = null,
                tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp).rotate(if (row.expanded) 90f else 0f))
        }
    }
}

@Composable
private fun NoteListItem(entry: NoteEntry, today: LocalDate, onOpenDate: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalCalendarAppearance.current
    val muted = colors.onSurfaceVariant
    val note = entry.note
    val dateLabel = remember(entry.date) { noteDateLabel(entry.date) }
    val relative = remember(entry.date, today) { listRelativeLabel(entry.date, today) }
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
