package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.domain.repository.IncidenciaRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Incidencias en memoria del flavor demo. */
@Singleton
class FakeIncidenciaRepository
    @Inject
    constructor() : IncidenciaRepository {
        private val incidencias = mutableListOf<Incidencia>()
        private val bloqueo = Mutex()

        override suspend fun listar(): List<Incidencia> =
            bloqueo.withLock {
                incidencias.sortedByDescending { it.creadaEnEpochSegundos }
            }

        override suspend fun listarPorCarga(cargaId: String): List<Incidencia> =
            bloqueo.withLock {
                incidencias.filter { it.cargaId == cargaId }
            }

        override suspend fun obtener(id: String): Incidencia? =
            bloqueo.withLock {
                incidencias.firstOrNull { it.id == id }
            }

        override suspend fun guardar(incidencia: Incidencia): Incidencia =
            bloqueo.withLock {
                val indice = incidencias.indexOfFirst { it.id == incidencia.id }
                if (indice >= 0) {
                    incidencias[indice] = incidencia
                } else {
                    incidencias.add(incidencia)
                }
                incidencia
            }
    }
