package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.Entrega
import bo.umsa.mikarga.domain.repository.EntregaRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Entregas en memoria del flavor demo. */
@Singleton
class FakeEntregaRepository
    @Inject
    constructor() : EntregaRepository {
        private val entregas = mutableListOf<Entrega>()
        private val bloqueo = Mutex()

        override suspend fun listar(): List<Entrega> =
            bloqueo.withLock {
                entregas.sortedByDescending { it.confirmadaEnEpochSegundos }
            }

        override suspend fun listarPorCarga(cargaId: String): List<Entrega> =
            bloqueo.withLock {
                entregas.filter { it.cargaId == cargaId }
            }

        override suspend fun obtener(id: String): Entrega? = bloqueo.withLock { entregas.firstOrNull { it.id == id } }

        override suspend fun guardar(entrega: Entrega): Entrega =
            bloqueo.withLock {
                val indice = entregas.indexOfFirst { it.id == entrega.id }
                if (indice >= 0) {
                    entregas[indice] = entrega
                } else {
                    entregas.add(entrega)
                }
                entrega
            }
    }
