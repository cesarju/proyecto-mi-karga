package bo.umsa.mikarga.domain.service

import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.PenalizacionTrafico
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SolicitudParada

/**
 * Contrato del motor de rutas remoto (FASE B3).
 *
 * Devuelve `null` cuando el servicio no esta disponible (sin red, token
 * invalido o cambio no relevante segun el backend). Los casos de uso aplican
 * entonces el motor local como respaldo, por lo que la app sigue funcionando
 * offline. El flavor demo usa [RemoteRoutingServiceLocal].
 */
interface RemoteRoutingService {
    /** POST /routes/optimize. */
    suspend fun optimizar(
        planta: Coordenada,
        paradas: List<SolicitudParada>,
    ): Ruta?

    /**
     * POST /routes/recalculate, o GET /routes/alternatives cuando
     * [alternativa] es verdadero.
     */
    suspend fun recalcular(
        ruta: Ruta,
        posicion: Coordenada,
        penalizacion: PenalizacionTrafico? = null,
        alternativa: Boolean = false,
        historial: List<Coordenada> = emptyList(),
        incidenciaGrave: Boolean = false,
        cargaModificada: Boolean = false,
    ): Ruta?
}
