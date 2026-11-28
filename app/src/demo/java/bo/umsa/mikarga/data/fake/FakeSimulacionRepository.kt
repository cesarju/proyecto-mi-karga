package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.repository.SimulacionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Conexion y registros pendientes simulados, sin servicios externos. */
@Singleton
class FakeSimulacionRepository
    @Inject
    constructor() : SimulacionRepository {
        private val estadoConexion = MutableStateFlow(true)
        private val totalPendientes = MutableStateFlow(0)
        private val bloqueo = Mutex()

        override val conectado: Flow<Boolean> = estadoConexion.asStateFlow()

        override val registrosPendientes: Flow<Int> = totalPendientes.asStateFlow()

        override suspend fun perderConexion() =
            bloqueo.withLock {
                estadoConexion.value = false
            }

        override suspend fun recuperarConexion() =
            bloqueo.withLock {
                estadoConexion.value = true
                totalPendientes.value = 0
            }

        override suspend fun registrarOffline() =
            bloqueo.withLock {
                if (!estadoConexion.value) totalPendientes.value += 1
            }
    }
