package bo.umsa.mikarga.domain.repository

import bo.umsa.mikarga.domain.model.Establecimiento

/** Puntos de entrega con direccion y coordenadas. */
interface EstablecimientoRepository {
    suspend fun listar(): List<Establecimiento>

    suspend fun crear(establecimiento: Establecimiento): Establecimiento

    suspend fun actualizar(establecimiento: Establecimiento): Establecimiento

    suspend fun cambiarActivo(
        id: String,
        activo: Boolean,
    ): Establecimiento
}
