package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.Vehiculo
import bo.umsa.mikarga.domain.repository.VehiculoRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Flota en memoria del flavor demo. */
@Singleton
class FakeVehiculoRepository
    @Inject
    constructor() : VehiculoRepository {
        private val vehiculos = DemoDatos.vehiculos.toMutableList()
        private val bloqueo = Mutex()

        override suspend fun listar(): List<Vehiculo> = bloqueo.withLock { vehiculos.toList() }

        override suspend fun crear(vehiculo: Vehiculo): Vehiculo =
            bloqueo.withLock {
                val nuevo = vehiculo.copy(id = vehiculo.id.ifBlank { UUID.randomUUID().toString() })
                vehiculos.add(0, nuevo)
                nuevo
            }

        override suspend fun actualizar(vehiculo: Vehiculo): Vehiculo =
            bloqueo.withLock {
                vehiculos[indiceDe(vehiculo.id)] = vehiculo
                vehiculo
            }

        override suspend fun cambiarEstado(
            id: String,
            estado: EstadoVehiculo,
        ): Vehiculo =
            bloqueo.withLock {
                val indice = indiceDe(id)
                val actualizado = vehiculos[indice].copy(estado = estado)
                vehiculos[indice] = actualizado
                actualizado
            }

        private fun indiceDe(id: String): Int =
            vehiculos.indexOfFirst { it.id == id }.takeIf { it >= 0 }
                ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro el vehiculo.")
    }
