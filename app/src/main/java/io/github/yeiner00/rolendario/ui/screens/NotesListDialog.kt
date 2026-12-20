package io.github.yeiner00.rolendario.ui.screens

import android.content.res.Resources
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.unit.dp
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.ui.theme.LocalCalendarAppearance
import io.github.yeiner00.rolendario.ui.theme.Spacing
import io.github.yeiner00.rolendario.ui.theme.morphingChipShapes
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.TextStyle
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.stateDescription
import io.github.yeiner00.rolendario.ui.theme.popupContainerColor
import java.time.YearMonth

/**
 * Un apunte con su fecha ya interpretada, listo para mostrar y filtrar. [markKey] es su marca
 * para filtrar: el id, o [DELETED_MARKS] si la marca ya no está en el catálogo.
 */
internal data class NoteEntry(val note: DayNote, val date: LocalDate, val searchKey: String, val markKey: String? = note.markId)

/** Todas las marcas eliminadas juntas: se ven iguales, así que se filtran juntas. */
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

/** Texto que se busca: una marca se encuentra por su nombre, detalle y horario ("capacitacion auxilios"). */
internal fun searchKeyOf(note: DayNote, catalog: MarkCatalog = MarkCatalog()): String =
    normalizeForSearch(note.markId?.let { listOfNotNull(catalog.nameOf(it), note.markDetail, note.markHoursText).joinToString(" ") } ?: note.text)

/** Minúsculas y sin tildes: "reunion" encuentra "Reunión". */
internal fun normalizeForSearch(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase(appLocale)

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
private fun noteDateLabel(resources: Resources, date: LocalDate): String {
    val day = date.dayOfWeek.getDisplayName(TextStyle.SHORT, appLocale).replace(".", "")
        .replaceFirstChar { it.titlecase(appLocale) }
    return resources.getString(R.string.logbook_day_label, day, date.dayOfMonth)
}

/** "Diciembre 2026". */
internal fun monthHeaderLabel(month: YearMonth): String =
    month.month.getDisplayName(TextStyle.FULL_STANDALONE, appLocale).replaceFirstChar { it.titlecase(appLocale) } + " ${month.year}"

/**
 * Distancia en palabras: días hasta dos meses; después meses y luego años, para que
 * una entrada vieja no diga "Hace 412 días".
 */
internal fun listRelativeLabel(resources: Resources, date: LocalDate, today: LocalDate): String {
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, date)
    if (kotlin.math.abs(days) < 60) return relativeDayLabel(resources, date, today) ?: resources.getString(R.string.day_today)
    val months = kotlin.math.abs(java.time.temporal.ChronoUnit.MONTHS.between(today, date)).toInt()
    return when {
        months >= 12 -> resources.getQuantityString(if (days > 0) R.plurals.years_in else R.plurals.years_ago,
            months / 12, months / 12)
        else -> resources.getQuantityString(if (days > 0) R.plurals.months_in else R.plurals.months_ago, months, months)
    }
}

/** Filas de la bitácora ya agrupadas, en el orden en que se muestran. */
internal sealed interface BitacoraRow {
    val key: String
    /** Próximos ([upcoming]) o Anteriores. */
    data class Section(val upcoming: Boolean) : BitacoraRow { override val key get() = if (upcoming) "header_up" else "header_past" }
    sealed interface Group : BitacoraRow {
        val count: Int
        /** Sin control de plegado si todos los registros deben quedar visibles. */
        val expanded: Boolean?
    }
    data class Month(
        override val key: String, val month: YearMonth, override val count: Int,
        override val expanded: Boolean?, val pinned: Int
    ) : Group
    data class Year(val year: Int, override val count: Int, override val expanded: Boolean?) : Group {
        override val key get() = "year_$year"
    }
    data class Item(val entry: NoteEntry) : BitacoraRow { override val key get() = "entry_${entry.note.id}" }
}

/**
 * El mes actual se abre en ambas secciones. [toggledGroups] contiene solo los grupos
 * cuyo estado cambió el usuario. Buscar o filtrar muestra todo sin alterar esa selección.
 */
internal fun bitacoraRows(
    sections: NoteSections, today: LocalDate, toggledGroups: Set<String>, expandAll: Boolean
): List<BitacoraRow> =
    buildList {
        val currentMonth = YearMonth.from(today)
        val through = today.plusDays(7)
        fun months(section: String, entries: List<NoteEntry>) {
            entries.groupBy { YearMonth.from(it.date) }.forEach { (month, items) ->
                val key = "month_${section}_$month"
                // Próximos está ordenado por fecha. El inicio de la lista permanece a la
                // vista incluso si los siete días cruzan a otro mes o año.
                val pinned = if (section == "up") items.count { it.date <= through } else 0
                val expanded = when {
                    expandAll || pinned == items.size -> null
                    key in toggledGroups -> month != currentMonth
                    else -> month == currentMonth
                }
                add(BitacoraRow.Month(key, month, items.size, expanded, pinned))
                val visible = if (expanded == false) pinned else items.size
                for (index in 0 until visible) add(BitacoraRow.Item(items[index]))
            }
        }
        if (sections.upcoming.isNotEmpty()) {
            add(BitacoraRow.Section(upcoming = true))
            months("up", sections.upcoming)
        }
        if (sections.past.isNotEmpty()) {
            add(BitacoraRow.Section(upcoming = false))
            sections.past.groupBy { it.date.year }.forEach { (year, entries) ->
                if (year == today.year) months("past", entries)
                else {
                    val expanded = if (expandAll) null else "year_$year" in toggledGroups
                    add(BitacoraRow.Year(year, entries.size, expanded))
                    if (expanded != false) months("past", entries)
                }
            }
        }
    }

/**
 * Bitácora: todos los apuntes y marcas del calendario, para repasar pendientes, encontrar
 * uno por su texto o ver solo un tipo. Al tocar un apunte se abre su día.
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
    var toggledGroups by rememberSaveable(today) { mutableStateOf(listOf<String>()) }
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
    val expandAll = query.isNotBlank() || filter != NoteFilter.All
    val rows = remember(sections, today, toggledGroups, expandAll) {
        bitacoraRows(sections, today, toggledGroups.toSet(), expandAll)
    }
    val listState = rememberLazyListState()

    NoteDialog(
        onDismissRequest = onDismiss,
        title = {
            // Bitácora: el registro de apuntes y marcas. El total va en el filtro «Todo».
            Text(stringResource(R.string.menu_logbook))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                when {
                    notes == null -> Unit
                    entries.isEmpty() -> Text(
                        stringResource(R.string.logbook_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("notes_list_empty")
                    )
                    else -> {
                        OutlinedTextField(
                            value = query, onValueChange = {
                                query = it
                                listState.requestScrollToItem(0)
                            },
                            placeholder = { Text(stringResource(R.string.logbook_search)) },
                            leadingIcon = { Icon(painterResource(R.drawable.symbol_search), contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth().testTag("notes_list_search")
                        )
                        // Solo aparecen los filtros con apuntes; con un solo tipo no hacen falta.
                        // Cada filtro es un icono y su cantidad, para que quepan en una línea;
                        // el nombre lo dice TalkBack.
                        if (counts.size > 2) FlowRow(
                            Modifier.fillMaxWidth().testTag("notes_list_filters"),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s)
                        ) {
                            counts.forEach { (option, count) ->
                                val name = when (option) {
                                    NoteFilter.All -> stringResource(R.string.logbook_filter_all)
                                    NoteFilter.Notes -> stringResource(R.string.logbook_filter_notes)
                                    is NoteFilter.OfMark -> catalog.nameOf(option.markId)
                                }
                                FilterChip(
                                    shapes = morphingChipShapes(),
                                    selected = filter == option,
                                    onClick = {
                                        filterKey = option.key
                                        listState.requestScrollToItem(0)
                                    },
                                    label = { Text("$count") },
                                    leadingIcon = { FilterIcon(option) },
                                    modifier = Modifier.testTag("notes_filter_${option.key.replace(':', '_')}")
                                        .semantics { contentDescription = "$name, $count" }
                                )
                            }
                        }
                        if (sections.isEmpty) Text(stringResource(if (query.isBlank()) R.string.logbook_no_kind else R.string.logbook_no_match),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).testTag("notes_list"),
                            verticalArrangement = Arrangement.spacedBy(Spacing.s)
                        ) {
                            rows.forEachIndexed { index, row ->
                                bitacoraRow(row, today, onOpenDate) { key ->
                                    // Si se toca el encabezado fijo, conservarlo al quitar sus filas.
                                    if (index < listState.firstVisibleItemIndex) listState.requestScrollToItem(index)
                                    toggledGroups = if (key in toggledGroups) toggledGroups - key else toggledGroups + key
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.testTag("notes_list_close")) { Text(stringResource(R.string.close)) } },
        dismissButton = {}
    )
}

private fun LazyListScope.bitacoraRow(
    row: BitacoraRow,
    today: LocalDate,
    onOpenDate: (LocalDate) -> Unit,
    onToggle: (String) -> Unit
) {
    when (row) {
        is BitacoraRow.Section -> stickyHeader(key = row.key, contentType = "header") {
            Text(stringResource(if (row.upcoming) R.string.logbook_upcoming else R.string.logbook_past),
                style = MaterialTheme.typography.labelLarge,
                color = if (row.upcoming) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().background(popupContainerColor()).padding(top = Spacing.xs).semantics { heading() })
        }
        is BitacoraRow.Group -> stickyHeader(key = row.key, contentType = "group") {
            LogbookGroupHeader(row) { onToggle(row.key) }
        }
        is BitacoraRow.Item -> item(key = row.key, contentType = "entry") { NoteListItem(row.entry, today, onOpenDate) }
    }
}

/** Figura del filtro: las formas para Todo, la insignia del apunte o la de la marca. */
@Composable
private fun FilterIcon(option: NoteFilter) {
    when (option) {
        NoteFilter.All -> Icon(painterResource(R.drawable.symbol_category), contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        NoteFilter.Notes -> NoteBadge(reminder = false, size = 18.dp)
        is NoteFilter.OfMark -> MarkBadge(LocalMarkCatalog.current[option.markId], size = 18.dp)
    }
}

@Composable
private fun LogbookGroupHeader(row: BitacoraRow.Group, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val title = when (row) {
        is BitacoraRow.Month -> monthHeaderLabel(row.month)
        is BitacoraRow.Year -> row.year.toString()
    }
    val expanded = row.expanded
    val count = if (row is BitacoraRow.Month && expanded == false && row.pinned > 0)
        stringResource(R.string.logbook_visible_count, row.pinned, row.count)
    else row.count.toString()
    val toggle = if (expanded != null) {
        val state = stringResource(if (expanded) R.string.a11y_expanded else R.string.a11y_collapsed)
        Modifier.heightIn(min = 48.dp).clickable(onClick = onToggle).semantics { stateDescription = state }
    } else Modifier
    Row(
        Modifier.fillMaxWidth().background(popupContainerColor()).testTag(row.key)
            .then(toggle).semantics { heading() }.padding(horizontal = Spacing.s, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Text(count, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        if (expanded != null) Icon(painterResource(R.drawable.symbol_keyboard_arrow_right), contentDescription = null,
            tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp).rotate(if (expanded) 90f else 0f))
    }
}

@Composable
private fun NoteListItem(entry: NoteEntry, today: LocalDate, onOpenDate: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val appearance = LocalCalendarAppearance.current
    val muted = colors.onSurfaceVariant
    val note = entry.note
    val past = entry.date < today
    val resources = LocalResources.current
    val dateLabel = remember(entry.date, resources) { noteDateLabel(resources, entry.date) }
    val relative = remember(entry.date, today, resources) { listRelativeLabel(resources, entry.date, today) }
    Card(
        onClick = { onOpenDate(entry.date) },
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.onSurface.copy(alpha = if (past) 0.025f else if (appearance.isDark) 0.06f else 0.04f),
            contentColor = if (past) muted else colors.onSurface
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
