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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.GuardHours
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

/**
 * Un apunte con su fecha ya interpretada, listo para mostrar y filtrar. [markKey] es su marca
 * para filtrar y sumar: el id, o [DELETED_MARKS] si la marca ya no está en el catálogo.
 */
internal data class NoteEntry(val note: DayNote, val date: LocalDate, val searchKey: String, val markKey: String? = note.markId)

/** Todas las marcas eliminadas juntas: se ven iguales, así que se filtran y se cuentan juntas. */
internal const val DELETED_MARKS = "~eliminadas"

internal fun markKeyOf(note: DayNote, catalog: MarkCatalog): String? =
    note.markId?.let { if (catalog[it] != null) it else DELETED_MARKS }

internal data class NoteSections(val upcoming: List<NoteEntry>, val past: List<NoteEntry>) {
    val isEmpty get() = upcoming.isEmpty() && past.isEmpty()
}

/**
 * Filtros de la lista: todo, los apuntes (con o sin recordar; la campana ya distingue los
 * recordatorios) o una marca. [key] es lo que se guarda al rotar la pantalla.
 */
internal sealed interface NoteFilter {
    val key: String
    fun matches(entry: NoteEntry): Boolean

    data object All : NoteFilter {
        override val key = "all"
        override fun matches(entry: NoteEntry) = true
    }
    data object Notes : NoteFilter {
        override val key = "notes"
        override fun matches(entry: NoteEntry) = !entry.note.isMark
    }
    /** Una marca por su [NoteEntry.markKey] ([DELETED_MARKS] para las eliminadas). */
    data class OfMark(val markId: String) : NoteFilter {
        override val key get() = "mark:$markId"
        override fun matches(entry: NoteEntry) = entry.markKey == markId
    }

    companion object {
        fun parse(key: String): NoteFilter = when {
            key == Notes.key -> Notes
            key.startsWith("mark:") -> OfMark(key.removePrefix("mark:"))
            else -> All
        }
    }
}

/**
 * Lo que suma una marca en un mes: cuántos días se registró y las horas de los registros
 * con horario ([withHours] de [days]); sirve para revisar recargos y extras en el pago.
 * Las eliminadas ([DELETED_MARKS]) solo cuentan días: sus horas mezclarían marcas distintas.
 */
internal data class MarkTotal(val markId: String, val days: Int, val minutes: Int, val withHours: Int)

/** Totales por marca de [entries], en el orden del catálogo (las eliminadas al final). */
internal fun markTotals(entries: List<NoteEntry>, catalog: MarkCatalog): List<MarkTotal> {
    val byMark = entries.mapNotNull { entry -> entry.markKey?.let { it to entry.note } }.groupBy({ it.first }, { it.second })
    val totals = byMark.map { (id, notes) ->
        val hours = if (id == DELETED_MARKS) emptyList() else notes.mapNotNull { GuardHours.parse(it.markHoursText) }
        MarkTotal(id, notes.size, hours.sumOf { it.minutes }, hours.size)
    }
    return catalog.sorted(totals) { it.markId }
}

/** Minutos que dura un horario; si el fin no pasa del inicio, cruza la medianoche. */
internal val GuardHours.minutes: Int get() {
    val from = start.toSecondOfDay() / 60
    val to = end.toSecondOfDay() / 60
    return if (to > from) to - from else to + 24 * 60 - from
}

/** "44 h" o "7 h 30 min". */
internal fun durationLabel(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60} h" else "${minutes / 60} h ${minutes % 60} min"

internal fun daysLabel(days: Int) = if (days == 1) "1 día" else "$days días"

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
internal fun noteSections(entries: List<NoteEntry>, today: LocalDate, query: String, filter: NoteFilter = NoteFilter.All): NoteSections {
    val terms = normalizeForSearch(query).split(' ').filter { it.isNotBlank() }
    val matching = entries.filter { entry -> filter.matches(entry) && terms.all { it in entry.searchKey } }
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
    /** Totales por marca del mes, bajo su primer encabezado. */
    data class Summary(val month: YearMonth, val totals: List<MarkTotal>) : BitacoraRow { override val key get() = "summary_$month" }
    data class Item(val entry: NoteEntry) : BitacoraRow { override val key get() = "entry_${entry.note.id}" }
}

/**
 * Próximos y Anteriores agrupados por mes. En Anteriores, los años antes del actual
 * van plegados en una fila con su total, salvo los de [expandedYears] o si [expandAll]
 * (al buscar o filtrar, para no esconder coincidencias). Un mes con marcas lleva su
 * resumen una sola vez, con el mes entero aunque el actual quede repartido en las dos
 * secciones.
 */
internal fun bitacoraRows(
    sections: NoteSections, today: LocalDate, expandedYears: Set<Int>, expandAll: Boolean,
    catalog: MarkCatalog = MarkCatalog()
): List<BitacoraRow> =
    buildList {
        val totalsByMonth = (sections.upcoming + sections.past).groupBy { YearMonth.from(it.date) }
            .mapValues { (_, items) -> markTotals(items, catalog) }
        val summarized = mutableSetOf<YearMonth>()
        fun months(section: String, entries: List<NoteEntry>, counted: Boolean) {
            entries.groupBy { YearMonth.from(it.date) }.forEach { (month, items) ->
                add(BitacoraRow.Month(section, month, if (counted) items.size else null))
                val totals = totalsByMonth[month].orEmpty()
                if (totals.isNotEmpty() && summarized.add(month)) add(BitacoraRow.Summary(month, totals))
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
 * Bitácora: todos los apuntes y marcas del calendario, para repasar pendientes, encontrar
 * uno por su texto o sumar las marcas de cada mes. Al tocar un apunte se abre su día.
 */
@Composable
internal fun NotesListDialog(
    notes: List<DayNote>?,
    today: LocalDate,
    onOpenDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filterKey by rememberSaveable { mutableStateOf(NoteFilter.All.key) }
    // Años anteriores abiertos; se olvidan al cerrar la bitácora.
    var expandedYears by rememberSaveable { mutableStateOf(listOf<Int>()) }
    val catalog = LocalMarkCatalog.current
    val entries = remember(notes, today, catalog) {
        notes.orEmpty().mapNotNull { note ->
            runCatching { listedDate(note, today) }.getOrNull()?.let {
                NoteEntry(note, it, searchKeyOf(note, catalog), markKeyOf(note, catalog))
            }
        }
    }
    // Todo, Apuntes si hay, y cada marca registrada en el orden del catálogo, con cuántos tiene.
    val counts: Map<NoteFilter, Int> = remember(entries, catalog) {
        val marks = catalog.sorted(entries.mapNotNull { it.markKey }.distinct()) { it }.map { NoteFilter.OfMark(it) }
        (listOf(NoteFilter.All, NoteFilter.Notes) + marks)
            .associateWith { f -> entries.count { f.matches(it) } }.filter { (f, n) -> f == NoteFilter.All || n > 0 }
    }
    // Un filtro de una marca que ya no tiene registros vuelve a Todo.
    val filter = NoteFilter.parse(filterKey).takeIf { it in counts } ?: NoteFilter.All
    val sections = remember(entries, today, query, filter) { noteSections(entries, today, query, filter) }

    NoteDialog(
        onDismissRequest = onDismiss,
        title = {
            // Bitácora: el registro de apuntes y marcas. El total va en el filtro «Todo».
            Text("Bitácora")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                when {
                    notes == null -> Unit
                    entries.isEmpty() -> Text(
                        "La bitácora está vacía. Toca + en un día para agregar un apunte o una marca.",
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
                        // Las marcas van con su insignia y su cantidad; el nombre lo dice TalkBack.
                        if (counts.size > 2) FlowRow(
                            Modifier.fillMaxWidth().testTag("notes_list_filters"),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s)
                        ) {
                            counts.forEach { (option, count) ->
                                val mark = (option as? NoteFilter.OfMark)?.markId
                                FilterChip(
                                    shapes = morphingChipShapes(),
                                    selected = filter == option,
                                    onClick = { filterKey = option.key },
                                    label = { Text(when (option) {
                                        NoteFilter.All -> "Todo $count"
                                        NoteFilter.Notes -> "Apuntes $count"
                                        is NoteFilter.OfMark -> "$count"
                                    }) },
                                    leadingIcon = mark?.let { { MarkBadge(catalog[it], size = 18.dp) } },
                                    modifier = Modifier.testTag("notes_filter_${option.key.replace(':', '_')}").then(
                                        if (mark == null) Modifier
                                        else Modifier.semantics { contentDescription = "${catalog.nameOf(mark)}, $count" })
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
                                expandAll = query.isNotBlank() || filter != NoteFilter.All, catalog = catalog).forEach { row ->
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
        is BitacoraRow.Summary -> item(key = row.key, contentType = "summary") { MonthSummary(row) }
        is BitacoraRow.Item -> item(key = row.key, contentType = "entry") { NoteListItem(row.entry, today, onOpenDate) }
    }
}

/**
 * Resumen del mes: una línea por marca con su insignia, días y horas ("Guardia de noche ·
 * 4 días · 44 h"). Las horas solo cuentan los registros con horario.
 */
@Composable
private fun MonthSummary(row: BitacoraRow.Summary) {
    val catalog = LocalMarkCatalog.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(bottom = Spacing.xs).testTag(row.key),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        row.totals.forEach { total ->
            val name = catalog.nameOf(total.markId)
            val hours = if (total.withHours > 0) durationLabel(total.minutes) else null
            Row(
                Modifier.fillMaxWidth().testTag("summary_${row.month}_${total.markId}").semantics(mergeDescendants = true) {
                    contentDescription = listOfNotNull(name, daysLabel(total.days),
                        hours?.replace(" h", " horas")?.replace(" min", " minutos")).joinToString(", ")
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.s)
            ) {
                MarkBadge(catalog[total.markId], size = 16.dp)
                Text(name, style = MaterialTheme.typography.labelMedium, color = muted, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(daysLabel(total.days), style = MaterialTheme.typography.labelMedium, color = muted)
                if (hours != null) Text(hours, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface)
            }
        }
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
