package io.github.yeiner00.rolendario.data.repository

import io.github.yeiner00.rolendario.data.UserMessageException
import io.github.yeiner00.rolendario.data.UiText
import io.github.yeiner00.rolendario.R
import androidx.room.withTransaction
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.data.entity.MarkDraft
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Catálogo de marcas que cada quien arma; los registros de cada día viven en [DayNoteRepository].
 * Eliminar una marca no borra sus registros: se siguen viendo como marca eliminada.
 */
class MarkRepository(private val database: AppDatabase) {
    private val dao = database.markDao()

    fun observeAll(): Flow<List<Mark>> = dao.observeAll()

    /** Registros por id de marca. */
    fun observeUses(): Flow<Map<String, Int>> =
        dao.observeUses().map { uses -> uses.associate { it.id to it.count } }.distinctUntilChanged()

    /**
     * Agrega la marca al final del catálogo. Usa [preferredId] si está libre (las guardias
     * sugeridas vuelven con "DAY" y "NIGHT"); si no, un id nuevo.
     */
    suspend fun create(draft: MarkDraft, preferredId: String? = null): Mark = database.withTransaction {
        val catalog = dao.all()
        draft.problem(catalog)?.let { throw UserMessageException(it) }
        val id = preferredId?.takeIf { wanted -> catalog.none { it.id == wanted } } ?: Mark.newId()
        val position = (catalog.maxOfOrNull { it.position } ?: -1) + 1
        draft.toMark(id, position).also { dao.insert(it) }
    }

    /** Cambia nombre, insignia, color u horario; los registros ya hechos conservan su horario. */
    suspend fun update(id: String, draft: MarkDraft) = database.withTransaction {
        val catalog = dao.all()
        val current = catalog.firstOrNull { it.id == id } ?: throw UserMessageException(GONE)
        draft.problem(catalog, editingId = id)?.let { throw UserMessageException(it) }
        dao.update(draft.toMark(id, current.position))
    }

    /** Lleva la marca al lugar [index] del catálogo y renumera el resto en orden. */
    suspend fun move(id: String, index: Int) = database.withTransaction {
        val catalog = dao.all().toMutableList()
        val from = catalog.indexOfFirst { it.id == id }
        if (from < 0) throw UserMessageException(GONE)
        catalog.add(index.coerceIn(0, catalog.lastIndex), catalog.removeAt(from))
        catalog.forEachIndexed { position, mark -> if (mark.position != position) dao.setPosition(mark.id, position) }
    }

    /** Quita la marca del catálogo; sus registros quedan. */
    suspend fun delete(id: String) {
        dao.delete(id)
    }

    private companion object {
        val GONE = UiText(R.string.mark_gone)
    }
}
