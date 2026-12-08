package io.github.yeiner00.rolendario.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.github.yeiner00.rolendario.data.entity.Mark
import kotlinx.coroutines.flow.Flow

/** Cuántos registros tiene una marca, para avisar antes de eliminarla. */
data class MarkUse(val id: String, val count: Int)

@Dao
interface MarkDao {
    /** El catálogo en el orden que eligió la persona. */
    @Query("SELECT * FROM marks ORDER BY position, rowid")
    fun observeAll(): Flow<List<Mark>>

    @Query("SELECT * FROM marks ORDER BY position, rowid")
    suspend fun all(): List<Mark>

    @Query("SELECT * FROM marks WHERE id = :id")
    suspend fun find(id: String): Mark?

    /** Registros por marca, también de las que ya no están en el catálogo. */
    @Query("SELECT guard AS id, COUNT(*) AS count FROM day_notes WHERE guard IS NOT NULL GROUP BY guard")
    fun observeUses(): Flow<List<MarkUse>>

    @Insert
    suspend fun insert(mark: Mark)

    /** Agrega la marca si su id aún no está en el catálogo; si ya está, no la toca. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(mark: Mark)

    @Update
    suspend fun update(mark: Mark): Int

    @Query("UPDATE marks SET position = :position WHERE id = :id")
    suspend fun setPosition(id: String, position: Int)

    @Query("DELETE FROM marks WHERE id = :id")
    suspend fun delete(id: String): Int
}
