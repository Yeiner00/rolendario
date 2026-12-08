package io.github.yeiner00.rolendario.ui.viewmodel

import android.util.Log
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.repository.DayNoteRepository
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class NoteListState(val date: LocalDate, val notes: List<DayNote> = emptyList(), val loading: Boolean = true, val error: Boolean = false)

data class NoteWindowState(
    val start: LocalDate? = null,
    val endInclusive: LocalDate? = null,
    val notesByDate: Map<String, List<DayNote>> = emptyMap(),
    val error: Boolean = false
) {
    fun forDate(date: LocalDate): NoteListState {
        if (start == null || endInclusive == null || date < start || date > endInclusive) return NoteListState(date)
        return NoteListState(date, notesByDate[date.toString()].orEmpty(), loading = false, error = error)
    }
}

sealed interface NoteSaveState {
    data object Idle : NoteSaveState
    data object Saving : NoteSaveState
    data object Success : NoteSaveState
    data class Error(val message: String) : NoteSaveState
}

@OptIn(ExperimentalCoroutinesApi::class)
class DayNotesState(private val repository: DayNoteRepository, private val scope: CoroutineScope, date: StateFlow<LocalDate>) {
    private val reload = MutableStateFlow(0)
    private val yearly = reload.flatMapLatest {
        repository.observeYearly().catch { emit(emptyList()) }
    }
    // Los anuales se repiten sin fin: solo se proyectan sobre los años cercanos al visible.
    private val visibleYears = date.map { (it.year - 1)..(it.year + 1) }.distinctUntilChanged()
    val calendarCounts = combine(
        reload.flatMapLatest { repository.observeCalendarCounts().catch { emit(emptyMap()) } },
        yearly, visibleYears
    ) { counts, yearlyNotes, years -> withYearlyCounts(counts, yearlyNotes, years) }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyMap())
    // Una consulta observable por mes, no por toque. Incluye ambos meses vecinos;
    // Room mantiene el contenido actualizado al guardar, editar o borrar notas.
    val window = combine(date.map { YearMonth.from(it) }.distinctUntilChanged(), reload) { month, _ -> month }
        .flatMapLatest { month ->
            val start = month.minusMonths(1).atDay(1)
            val end = month.plusMonths(1).atEndOfMonth()
            combine(repository.observeWindow(start, end), yearly) { notes, yearlyNotes ->
                NoteWindowState(start, end, groupWithYearly(notes, yearlyNotes, start, end))
            }
                .flowOn(Dispatchers.Default)
                .catch { emit(NoteWindowState(start, end, error = true)) }
            // Sin estado de carga intermedio: la ventana anterior sigue sirviendo
            // para fechas cubiertas mientras llega la siguiente consulta.
        }.stateIn(scope, SharingStarted.WhileSubscribed(5000), NoteWindowState())
    /** Todos los apuntes; solo se consulta mientras la lista de Apuntes está abierta. */
    fun observeAll(): Flow<List<DayNote>> = repository.observeAll().flowOn(Dispatchers.Default)
    private val _save = MutableStateFlow<NoteSaveState>(NoteSaveState.Idle)
    val save: StateFlow<NoteSaveState> = _save.asStateFlow()

    fun retry() { reload.value++ }
    fun reset() { if (_save.value != NoteSaveState.Saving) _save.value = NoteSaveState.Idle }
    fun save(date: LocalDate, text: String, time: LocalTime?, id: String?, repeatYearly: Boolean = false) = mutate {
        repository.save(date, text, time, id, repeatYearly)
    }
    /** Registra la marca en el día con [hours] (null: sin horario); si ya estaba, cambia su horario. */
    fun saveMark(date: LocalDate, markId: String, hours: GuardHours?) = mutate { repository.saveMark(date, markId, hours) }
    fun delete(note: DayNote) = mutate { repository.delete(note) }
    private var restoreRemindersJob: Job? = null
    fun restoreReminders(): Job {
        restoreRemindersJob?.takeIf { it.isActive }?.let { return it }
        return scope.launch {
            try { repository.reschedule() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { Log.e("DayNotes", "No se pudieron restaurar los avisos", failure) }
        }.also { restoreRemindersJob = it }
    }

    private fun mutate(operation: suspend () -> Any?) {
        val previous = _save.value
        if ((previous != NoteSaveState.Idle && previous !is NoteSaveState.Error) ||
            !_save.compareAndSet(previous, NoteSaveState.Saving)) return
        scope.launch {
            try { operation(); _save.value = NoteSaveState.Success }
            catch (cancelled: CancellationException) { _save.value = NoteSaveState.Idle; throw cancelled }
            catch (invalid: IllegalArgumentException) { _save.value = NoteSaveState.Error(invalid.message ?: "Revisa el detalle.") }
            catch (_: Exception) { _save.value = NoteSaveState.Error("No se pudo guardar el cambio. Tu texto sigue aquí; inténtalo de nuevo.") }
        }
    }
}

/** Años posteriores al de origen en que un anual cae dentro del rango. */
private fun DayNote.occurrencesIn(start: LocalDate, endInclusive: LocalDate): List<LocalDate> {
    val origin = LocalDate.parse(date)
    return (maxOf(start.year, origin.year + 1)..endInclusive.year)
        .map(::occurrenceIn).filter { it in start..endInclusive }
}

/** Notas de la ventana más las repeticiones de los anuales, en orden de creación. */
internal fun groupWithYearly(
    notes: List<DayNote>, yearly: List<DayNote>, start: LocalDate, endInclusive: LocalDate
): Map<String, List<DayNote>> {
    val grouped = notes.groupByTo(mutableMapOf(), DayNote::date)
    yearly.forEach { note ->
        note.occurrencesIn(start, endInclusive).forEach { grouped.getOrPut(it.toString(), ::mutableListOf).add(note) }
    }
    return grouped
}

internal fun withYearlyCounts(
    counts: Map<LocalDate, DayNoteCounts>, yearly: List<DayNote>, years: IntRange
): Map<LocalDate, DayNoteCounts> {
    if (yearly.isEmpty()) return counts
    val result = counts.toMutableMap()
    val start = LocalDate.of(years.first, 1, 1)
    val end = LocalDate.of(years.last, 12, 31)
    yearly.forEach { note ->
        note.occurrencesIn(start, end).forEach { day ->
            val current = result[day] ?: DayNoteCounts()
            result[day] = current.copy(reminders = current.reminders + 1)
        }
    }
    return result
}
