package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Establecimiento
import bo.umsa.mikarga.domain.repository.EstablecimientoRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Establecimientos en memoria del flavor demo. */
@Singleton
class FakeEstablecimientoRepository
    @Inject
    constructor() : EstablecimientoRepository {
        private val establecimientos = DemoDatos.establecimientos.toMutableList()
        private val bloqueo = Mutex()

        override suspend fun listar(): List<Establecimiento> = bloqueo.withLock { establecimientos.toList() }

        override suspend fun crear(establecimiento: Establecimiento): Establecimiento =
            bloqueo.withLock {
                val nuevo =
                    establecimiento.copy(id = establecimiento.id.ifBlank { UUID.randomUUID().toString() })
                establecimientos.add(0, nuevo)
                nuevo
            }

        override suspend fun actualizar(establecimiento: Establecimiento): Establecimiento =
            bloqueo.withLock {
                establecimientos[indiceDe(establecimiento.id)] = establecimiento
                establecimiento
            }

        override suspend fun cambiarActivo(
            id: String,
            activo: Boolean,
        ): Establecimiento =
            bloqueo.withLock {
                val indice = indiceDe(id)
                val actualizado = establecimientos[indice].copy(activo = activo)
                establecimientos[indice] = actualizado
                actualizado
            }

        private fun indiceDe(id: String): Int =
            establecimientos.indexOfFirst { it.id == id }.takeIf { it >= 0 }
                ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro el establecimiento.")
    }
