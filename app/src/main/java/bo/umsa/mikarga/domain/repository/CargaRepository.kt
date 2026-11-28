package bo.umsa.mikarga.domain.repository

import bo.umsa.mikarga.domain.model.Carga

/** Cargas agrupadas por logistica y consultadas por el conductor. */
interface CargaRepository {
    suspend fun listar(): List<Carga>

    suspend fun obtener(id: String): Carga?

    suspend fun crear(carga: Carga): Carga

    suspend fun actualizar(carga: Carga): Carga
}
