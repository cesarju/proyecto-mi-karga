package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.service.NavegacionService
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

/** Navegacion simulada: trazado local y URI de Google Maps para abrir la ruta. */
@Singleton
class NavegacionLocal
    @Inject
    constructor() : NavegacionService {
        override fun trazadoHaciaSiguiente(
            ruta: Ruta,
            posicion: Coordenada,
        ): List<Coordenada> = listOfNotNull(posicion, ruta.siguiente?.coordenada)

        override fun uriGoogleMaps(
            destino: Coordenada,
            etiqueta: String,
        ): String {
            val nombre = URLEncoder.encode(etiqueta, "UTF-8")
            return "https://www.google.com/maps/dir/?api=1&travelmode=driving" +
                "&destination=${destino.latitud},${destino.longitud}&destination_name=$nombre"
        }
    }
