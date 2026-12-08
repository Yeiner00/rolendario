package io.github.yeiner00.rolendario.data.repository

import androidx.room.withTransaction
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.GuardSchedule
import io.github.yeiner00.rolendario.data.entity.GuardShift
import io.github.yeiner00.rolendario.data.entity.Mark
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Catálogo de marcas que cada quien arma; los registros de cada día viven en [DayNoteRepository]. */
class MarkRepository(private val database: AppDatabase) {
    private val dao = database.markDao()

    fun observeAll(): Flow<List<Mark>> = dao.observeAll()

    /** Horario de las guardias nuevas, leído de sus marcas; la que falte toma el original. */
    fun observeGuardSchedule(): Flow<GuardSchedule> = dao.observeAll().map(GuardSchedule::from).distinctUntilChanged()

    /** Guarda el horario de las dos guardias; agrega sus marcas si el catálogo aún no las tiene. */
    suspend fun saveGuardSchedule(schedule: GuardSchedule) {
        require(schedule.problem == null) { schedule.problem!! }
        database.withTransaction {
            GuardShift.entries.forEach { shift ->
                val hours = schedule.hours(shift).text
                if (dao.updateHours(shift.name, hours) == 0) dao.insertIfMissing(Mark.guard(shift, hours))
            }
        }
    }
}
