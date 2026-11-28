package bo.umsa.mikarga.domain.repository

import bo.umsa.mikarga.domain.model.Incidencia

/** Persistencia de incidencias reportadas durante el recorrido. */
interface IncidenciaRepository {
    suspend fun listar(): List<Incidencia>

    suspend fun listarPorCarga(cargaId: String): List<Incidencia>

    suspend fun obtener(id: String): Incidencia?

    suspend fun guardar(incidencia: Incidencia): Incidencia
}
