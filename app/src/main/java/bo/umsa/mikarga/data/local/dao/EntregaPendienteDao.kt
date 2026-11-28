package bo.umsa.mikarga.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import bo.umsa.mikarga.data.local.entity.EntregaPendienteEntity
import kotlinx.coroutines.flow.Flow

/** Cola de entregas confirmadas sin conexion. */
@Dao
interface EntregaPendienteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertar(entrega: EntregaPendienteEntity): Long

    @Query(
        "SELECT * FROM entregas_pendientes WHERE estado = 'pendiente' " +
            "ORDER BY creado_en ASC LIMIT :limite",
    )
    suspend fun obtenerPendientes(limite: Int): List<EntregaPendienteEntity>

    @Query("SELECT * FROM entregas_pendientes WHERE client_id = :clientId LIMIT 1")
    suspend fun obtener(clientId: String): EntregaPendienteEntity?

    @Query("SELECT * FROM entregas_pendientes WHERE carga_id = :cargaId ORDER BY creado_en ASC")
    suspend fun porCarga(cargaId: String): List<EntregaPendienteEntity>

    @Query("SELECT * FROM entregas_pendientes ORDER BY creado_en DESC")
    suspend fun listarTodas(): List<EntregaPendienteEntity>

    @Query("SELECT COUNT(*) FROM entregas_pendientes WHERE estado = 'pendiente'")
    fun contarPendientes(): Flow<Int>

    @Query("UPDATE entregas_pendientes SET estado = 'sincronizada' WHERE id IN (:ids)")
    suspend fun marcarSincronizadas(ids: List<Long>)

    @Query(
        "UPDATE entregas_pendientes SET intentos = :intentos, estado = 'fallida' " +
            "WHERE id = :id",
    )
    suspend fun marcarFallida(
        id: Long,
        intentos: Int,
    )

    @Query("UPDATE entregas_pendientes SET estado = 'pendiente' WHERE estado = 'fallida'")
    suspend fun reprogramarFallidas()
}
