package bo.umsa.mikarga.domain.repository

import kotlinx.coroutines.flow.Flow

/** Estado de la conexion y de los registros guardados localmente en la demo. */
interface SimulacionRepository {
    val conectado: Flow<Boolean>

    val registrosPendientes: Flow<Int>

    suspend fun perderConexion()

    suspend fun recuperarConexion()

    suspend fun registrarOffline()
}
