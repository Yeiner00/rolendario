package com.example.ui.viewmodel

import android.util.Log
import com.example.data.entity.DayNote
import com.example.data.repository.DayNoteRepository
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class NoteListState(val date: LocalDate, val notes: List<DayNote> = emptyList(), val loading: Boolean = true, val error: Boolean = false)

sealed interface NoteSaveState {
    data object Idle : NoteSaveState
    data object Saving : NoteSaveState
    data object Success : NoteSaveState
    data class Error(val message: String) : NoteSaveState
}

@OptIn(ExperimentalCoroutinesApi::class)
class DayNotesState(private val repository: DayNoteRepository, private val scope: CoroutineScope, date: StateFlow<LocalDate>) {
    private val reload = MutableStateFlow(0)
    val calendarCounts = reload.flatMapLatest {
        repository.observeCalendarCounts().catch { emit(emptyMap()) }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val list = combine(date, reload) { selected, _ -> selected }.flatMapLatest { selected ->
        repository.observe(selected).map { NoteListState(selected, it, loading = false) }
            .onStart { emit(NoteListState(selected)) }
            .catch { emit(NoteListState(selected, loading = false, error = true)) }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), NoteListState(date.value))
    private val _save = MutableStateFlow<NoteSaveState>(NoteSaveState.Idle)
    val save: StateFlow<NoteSaveState> = _save.asStateFlow()

    fun retry() { reload.value++ }
    fun reset() { if (_save.value != NoteSaveState.Saving) _save.value = NoteSaveState.Idle }
    fun save(date: LocalDate, text: String, time: LocalTime?, id: String?) = mutate {
        repository.save(date, text, time, id)
    }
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
