package bo.umsa.mikarga.domain.service

import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.PenalizacionTrafico
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SolicitudParada

/**
 * Contrato de optimizacion de rutas. La implementacion actual es local (demo);
 * mas adelante puede sustituirse por una implementacion remota sin tocar el dominio.
 * La navegacion (trazado hacia la siguiente parada) vive en [NavegacionService].
 */
interface RoutingService {
    fun calcular(
        planta: Coordenada,
        paradas: List<SolicitudParada>,
        velocidadKmH: Double,
    ): Ruta

    fun recalcular(
        ruta: Ruta,
        posicion: Coordenada,
        velocidadKmH: Double,
        penalizacion: PenalizacionTrafico? = null,
        alternativa: Boolean = false,
    ): Ruta

    fun distanciaMetros(
        origen: Coordenada,
        destino: Coordenada,
    ): Double
}
