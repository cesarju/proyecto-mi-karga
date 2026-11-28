package bo.umsa.mikarga.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import bo.umsa.mikarga.data.local.entity.IncidenciaPendienteEntity
import kotlinx.coroutines.flow.Flow

/** Cola de incidencias del conductor. */
@Dao
interface IncidenciaPendienteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertar(incidencia: IncidenciaPendienteEntity): Long

    @Query(
        "SELECT * FROM incidencias_pendientes WHERE estado = 'pendiente' " +
            "ORDER BY creado_en ASC LIMIT :limite",
    )
    suspend fun obtenerPendientes(limite: Int): List<IncidenciaPendienteEntity>

    @Query("SELECT * FROM incidencias_pendientes WHERE ruta_id = :rutaId ORDER BY creado_en ASC")
    suspend fun porCarga(rutaId: String): List<IncidenciaPendienteEntity>

    @Query("SELECT * FROM incidencias_pendientes ORDER BY creado_en DESC")
    suspend fun listarTodas(): List<IncidenciaPendienteEntity>

    @Query("SELECT COUNT(*) FROM incidencias_pendientes WHERE estado = 'pendiente'")
    fun contarPendientes(): Flow<Int>

    @Query("UPDATE incidencias_pendientes SET estado = 'sincronizada' WHERE id IN (:ids)")
    suspend fun marcarSincronizadas(ids: List<Long>)

    @Query(
        "UPDATE incidencias_pendientes SET intentos = :intentos, estado = 'fallida' " +
            "WHERE id = :id",
    )
    suspend fun marcarFallida(
        id: Long,
        intentos: Int,
    )
}
