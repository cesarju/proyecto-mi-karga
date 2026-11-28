package bo.umsa.mikarga.domain.repository

import bo.umsa.mikarga.domain.model.Posicion
import kotlinx.coroutines.flow.Flow

/** Contrato del repositorio de posiciones GPS (offline-first). */
interface PosicionRepository {
    /** Posiciones pendientes de sincronizar, observadas como flujo. */
    fun pendientes(): Flow<List<Posicion>>

    /** Numero de posiciones pendientes, observado como flujo. */
    fun contarPendientes(): Flow<Int>

    /** Lote pendiente ordenado por fecha de captura (recorded_at). */
    suspend fun obtenerPendientes(limite: Int): List<Posicion>

    /** Guarda una posicion localmente (Room), antes de cualquier envio. */
    suspend fun guardar(posicion: Posicion)

    /** Marca como sincronizadas las posiciones indicadas. */
    suspend fun marcarSincronizadas(ids: List<Long>)
}
