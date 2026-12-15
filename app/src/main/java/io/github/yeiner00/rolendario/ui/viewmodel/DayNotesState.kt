package io.github.yeiner00.rolendario.ui.viewmodel

import io.github.yeiner00.rolendario.data.UserMessageException
import io.github.yeiner00.rolendario.data.UiText
import io.github.yeiner00.rolendario.R
import android.util.Log
import io.github.yeiner00.rolendario.data.entity.DayNote
import io.github.yeiner00.rolendario.data.entity.DayNoteCounts
import io.github.yeiner00.rolendario.data.entity.GuardHours
import io.github.yeiner00.rolendario.data.entity.toDayNoteCounts
import io.github.yeiner00.rolendario.data.repository.DayNoteRepository
import io.github.yeiner00.rolendario.ui.screens.visibleGridDates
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
    val error: Boolean = false,
    val outsideSelection: NoteListState? = null
) {
    fun forDate(date: LocalDate): NoteListState {
        if (outsideSelection?.date == date) return outsideSelection
        if (start == null || endInclusive == null || date < start || date > endInclusive) return NoteListState(date)
        return NoteListState(date, notesByDate[date.toString()].orEmpty(), loading = false, error = error)
    }

    /**
     * Los conteos del calendario, sacados de las notas ya cargadas: un solo origen con el mismo
     * error y reintento que el panel. Una fecha ilegible se omite en vez de vaciar todo.
     */
    fun countsByDate(): Map<LocalDate, DayNoteCounts> = notesByDate.entries.mapNotNull { (raw, notes) ->
        runCatching { LocalDate.parse(raw) }.getOrNull()?.let { it to notes.toDayNoteCounts() }
    }.toMap()

    companion object {
        /**
         * Lo que cubre la ventana de [month]: la rejilla completa de los meses vecinos, que el
         * carrusel ya dibuja al deslizar y que se asoma a mes±2.
         */
        fun rangeFor(month: YearMonth): ClosedRange<LocalDate> =
            visibleGridDates(month.minusMonths(1)).first()..visibleGridDates(month.plusMonths(1)).last()
    }
}

sealed interface NoteSaveState {
    data object Idle : NoteSaveState
    data object Saving : NoteSaveState
    data object Success : NoteSaveState
    data class Error(val message: UiText) : NoteSaveState
}

@OptIn(ExperimentalCoroutinesApi::class)
class DayNotesState(
    private val repository: DayNoteRepository,
    private val scope: CoroutineScope,
    visibleMonth: StateFlow<YearMonth>,
    selectedDate: StateFlow<LocalDate>
) {
    private val reload = MutableStateFlow(0)
    // Los anuales se repiten sin fin: se proyectan sobre la ventana visible.
    private val yearly = repository.observeYearly()
    // Deslizar cambia el mes visible sin mover la selección del panel. Si queda lejos,
    // consultar solo ese día adicional, sin cargar todos los meses intermedios.
    private val ranges = visibleMonth.map { NoteWindowState.rangeFor(it) }
    private val coverage = combine(ranges, selectedDate) { range, date ->
        range to date.takeUnless { it in range }
    }.distinctUntilChanged()

    val window = combine(coverage, reload) { dates, _ -> dates }
        .flatMapLatest { (range, outside) ->
            val start = range.start
            val end = range.endInclusive
            val panel = if (outside == null) flowOf(emptyList()) else repository.observeWindow(outside, outside)
            combine(repository.observeWindow(start, end), yearly, panel) { notes, yearlyNotes, panelNotes ->
                val selection = outside?.let { day ->
                    val grouped = groupWithYearly(panelNotes, yearlyNotes, day, day)
                    NoteListState(day, grouped[day.toString()].orEmpty(), loading = false)
                }
                NoteWindowState(start, end, groupWithYearly(notes, yearlyNotes, start, end), outsideSelection = selection)
            }
                .flowOn(Dispatchers.Default)
                .catch {
                    emit(NoteWindowState(start, end, error = true, outsideSelection = outside?.let {
                        NoteListState(it, loading = false, error = true)
                    }))
                }
            // Sin estado de carga intermedio: la ventana anterior sigue sirviendo
            // para fechas cubiertas mientras llega la siguiente consulta.
        }.stateIn(scope, SharingStarted.WhileSubscribed(5000), NoteWindowState())
    /** Todos los apuntes; solo se consulta mientras la lista de Apuntes está abierta. */
    fun observeAll(): Flow<List<DayNote>> = repository.observeAll().flowOn(Dispatchers.Default)
    private val _save = MutableStateFlow<NoteSaveState>(NoteSaveState.Idle)
    val save: StateFlow<NoteSaveState> = _save.asStateFlow()

    fun retry() { reload.value++ }
    fun reset() { if (_save.value != NoteSaveState.Saving) _save.value = NoteSaveState.Idle }
    fun save(date: LocalDate, text: String, time: LocalTime?, id: String?, repeatYearly: Boolean = false,
             alerts: String? = null, originalDate: LocalDate = date) = mutate {
        repository.save(date, text, time, id, repeatYearly, alerts, originalDate)
    }
    /** Registra la marca en el día con [hours] (null: sin horario) y su [detail]; si ya estaba, los cambia. */
    fun saveMark(date: LocalDate, markId: String, hours: GuardHours?, detail: String = "",
                 alerts: String? = null, originalDate: LocalDate = date, editingId: String? = null) =
        mutate { repository.saveMark(date, markId, hours, detail, alerts, originalDate, editingId) }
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
            try {
                // La ventana observable de Room entrega los datos actualizados.
                val _ = operation()
                _save.value = NoteSaveState.Success
            }
            catch (cancelled: CancellationException) { _save.value = NoteSaveState.Idle; throw cancelled }
            catch (invalid: UserMessageException) { _save.value = NoteSaveState.Error(invalid.text) }
            catch (_: IllegalArgumentException) { _save.value = NoteSaveState.Error(UiText(R.string.note_problem_generic)) }
            catch (_: Exception) { _save.value = NoteSaveState.Error(UiText(R.string.note_save_failed)) }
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
