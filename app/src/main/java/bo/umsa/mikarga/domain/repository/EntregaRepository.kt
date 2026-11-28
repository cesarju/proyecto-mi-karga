package bo.umsa.mikarga.domain.repository

import bo.umsa.mikarga.domain.model.Entrega

/** Persistencia de entregas registradas por los conductores. */
interface EntregaRepository {
    suspend fun listar(): List<Entrega>

    suspend fun listarPorCarga(cargaId: String): List<Entrega>

    suspend fun obtener(id: String): Entrega?

    suspend fun guardar(entrega: Entrega): Entrega
}
