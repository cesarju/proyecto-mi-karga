package bo.umsa.mikarga.domain.service

import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.Ruta

/** Contrato de navegacion: trazado hacia la siguiente parada y enlace externo. */
interface NavegacionService {
    /** Puntos que van desde la posicion actual hasta la siguiente parada. */
    fun trazadoHaciaSiguiente(
        ruta: Ruta,
        posicion: Coordenada,
    ): List<Coordenada>

    /** URI de Google Maps para abrir la navegacion hacia el destino. */
    fun uriGoogleMaps(
        destino: Coordenada,
        etiqueta: String,
    ): String

    /** URI con origen real, todas las paradas pendientes y destino en la ultima. */
    fun uriGoogleMaps(
        ruta: Ruta,
        origen: Coordenada,
    ): String
}
