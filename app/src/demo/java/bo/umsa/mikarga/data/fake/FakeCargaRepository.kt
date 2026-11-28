package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.repository.CargaRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Cargas en memoria del flavor demo. Se inicia vacia para probar el flujo. */
@Singleton
class FakeCargaRepository
    @Inject
    constructor() : CargaRepository {
        private val cargas = mutableListOf<Carga>()
        private val bloqueo = Mutex()

        override suspend fun listar(): List<Carga> = bloqueo.withLock { cargas.sortedByDescending { it.creadaEnEpochSegundos } }

        override suspend fun obtener(id: String): Carga? = bloqueo.withLock { cargas.firstOrNull { it.id == id } }

        override suspend fun crear(carga: Carga): Carga =
            bloqueo.withLock {
                val nueva = carga.copy(id = carga.id.ifBlank { UUID.randomUUID().toString() })
                cargas.add(0, nueva)
                nueva
            }

        override suspend fun actualizar(carga: Carga): Carga =
            bloqueo.withLock {
                val indice =
                    cargas.indexOfFirst { it.id == carga.id }.takeIf { it >= 0 }
                        ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro la carga.")
                cargas[indice] = carga
                carga
            }
    }
