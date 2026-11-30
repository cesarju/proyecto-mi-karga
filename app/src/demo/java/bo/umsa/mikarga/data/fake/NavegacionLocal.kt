package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.service.NavegacionService
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Navegacion local: trazado simple y URI de Google Maps para abrir la ruta. */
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
                "&destination=${destino.texto()}&destination_name=$nombre"
        }

        override fun uriGoogleMaps(
            ruta: Ruta,
            origen: Coordenada,
        ): String {
            val pendientes = ruta.pendientes
            val destino = pendientes.last()
            val parametros =
                mutableListOf(
                    "api=1",
                    "travelmode=driving",
                    "origin=${URLEncoder.encode(origen.texto(), "UTF-8")}",
                )
            val waypoints = pendientes.dropLast(1).joinToString("|") { it.coordenada.texto() }
            if (waypoints.isNotBlank()) parametros.add("waypoints=${URLEncoder.encode(waypoints, "UTF-8")}")
            parametros.add("destination=${URLEncoder.encode(destino.coordenada.texto(), "UTF-8")}")
            parametros.add("destination_name=${URLEncoder.encode(destino.nombre, "UTF-8")}")
            return "https://www.google.com/maps/dir/?${parametros.joinToString("&")}"
        }

        private fun Coordenada.texto(): String = String.format(Locale.US, "%.6f,%.6f", latitud, longitud)
    }
