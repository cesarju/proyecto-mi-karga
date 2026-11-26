package bo.umsa.mikarga.domain.repository

import bo.umsa.mikarga.domain.model.Posicion
import kotlinx.coroutines.flow.Flow

/** Contrato del repositorio de posiciones GPS. */
interface PosicionRepository {
    /** Posiciones pendientes de sincronizar, observadas como flujo. */
    fun pendientes(): Flow<List<Posicion>>

    /** Guarda una posicion localmente (Room). */
    suspend fun guardar(posicion: Posicion)

    /** Marca como sincronizadas las posiciones indicadas. */
    suspend fun marcarSincronizadas(ids: List<Long>)
}
