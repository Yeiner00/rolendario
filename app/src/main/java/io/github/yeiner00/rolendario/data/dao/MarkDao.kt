package io.github.yeiner00.rolendario.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.yeiner00.rolendario.data.entity.Mark
import kotlinx.coroutines.flow.Flow

@Dao
interface MarkDao {
    /** El catálogo en el orden que eligió la persona. */
    @Query("SELECT * FROM marks ORDER BY position, rowid")
    fun observeAll(): Flow<List<Mark>>

    @Query("SELECT * FROM marks WHERE id = :id")
    suspend fun find(id: String): Mark?

    /** Agrega la marca si su id aún no está en el catálogo; si ya está, no la toca. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(mark: Mark)

    @Query("UPDATE marks SET hours = :hours WHERE id = :id")
    suspend fun updateHours(id: String, hours: String?): Int
}
