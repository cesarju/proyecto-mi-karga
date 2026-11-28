package bo.umsa.mikarga.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import bo.umsa.mikarga.data.local.entity.EvidenciaPendienteEntity
import kotlinx.coroutines.flow.Flow

/** Cola de evidencias comprimidas esperando subida a Supabase Storage. */
@Dao
interface EvidenciaPendienteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertar(evidencia: EvidenciaPendienteEntity): Long

    @Query(
        "SELECT * FROM evidencias_pendientes WHERE estado = 'pendiente' " +
            "ORDER BY creado_en ASC LIMIT :limite",
    )
    suspend fun obtenerPendientes(limite: Int): List<EvidenciaPendienteEntity>

    @Query("SELECT * FROM evidencias_pendientes WHERE entrega_client_id = :entregaClientId")
    suspend fun porEntrega(entregaClientId: String): List<EvidenciaPendienteEntity>

    @Query(
        "SELECT COUNT(*) FROM evidencias_pendientes " +
            "WHERE estado = 'pendiente' AND entrega_client_id = :entregaClientId",
    )
    fun contarPendientesDe(entregaClientId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM evidencias_pendientes WHERE estado = 'pendiente'")
    fun contarPendientes(): Flow<Int>

    @Query(
        "UPDATE evidencias_pendientes SET estado = 'sincronizada', ruta_remota = :rutaRemota " +
            "WHERE id = :id",
    )
    suspend fun marcarSubida(
        id: Long,
        rutaRemota: String,
    )

    @Query(
        "UPDATE evidencias_pendientes SET intentos = :intentos, estado = 'fallida' " +
            "WHERE id = :id",
    )
    suspend fun marcarFallida(
        id: Long,
        intentos: Int,
    )
}
