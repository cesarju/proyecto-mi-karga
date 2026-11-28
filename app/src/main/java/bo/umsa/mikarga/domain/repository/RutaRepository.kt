package bo.umsa.mikarga.domain.repository

import bo.umsa.mikarga.domain.model.Ruta

/** Contrato de persistencia de rutas y rutas alternativas del flavor demo. */
interface RutaRepository {
    suspend fun obtener(cargaId: String): Ruta?

    suspend fun obtenerPorId(id: String): Ruta?

    suspend fun guardar(ruta: Ruta): Ruta

    suspend fun listarActivas(): List<Ruta>

    suspend fun listarPorConductor(conductorId: String): List<Ruta>
}
