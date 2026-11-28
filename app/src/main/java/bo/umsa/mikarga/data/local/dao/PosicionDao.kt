package bo.umsa.mikarga.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import bo.umsa.mikarga.data.local.entity.PosicionEntity
import kotlinx.coroutines.flow.Flow

/** Acceso a datos de posiciones GPS en Room. */
@Dao
interface PosicionDao {
    @Insert
    suspend fun insertar(posicion: PosicionEntity): Long

    @Query("SELECT * FROM posiciones WHERE sincronizada = 0 ORDER BY timestamp ASC")
    fun pendientes(): Flow<List<PosicionEntity>>

    @Query("SELECT COUNT(*) FROM posiciones WHERE sincronizada = 0")
    fun contarPendientes(): Flow<Int>

    @Query("SELECT * FROM posiciones WHERE sincronizada = 0 ORDER BY timestamp ASC LIMIT :limite")
    suspend fun obtenerPendientes(limite: Int): List<PosicionEntity>

    @Query("UPDATE posiciones SET sincronizada = 1 WHERE id IN (:ids)")
    suspend fun marcarSincronizadas(ids: List<Long>)
}
