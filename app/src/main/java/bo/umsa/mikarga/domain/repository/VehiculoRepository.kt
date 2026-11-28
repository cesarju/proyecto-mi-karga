package bo.umsa.mikarga.domain.repository

import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.Vehiculo

/** Flota de vehiculos. La placa es unica. */
interface VehiculoRepository {
    suspend fun listar(): List<Vehiculo>

    suspend fun crear(vehiculo: Vehiculo): Vehiculo

    suspend fun actualizar(vehiculo: Vehiculo): Vehiculo

    suspend fun cambiarEstado(
        id: String,
        estado: EstadoVehiculo,
    ): Vehiculo
}
