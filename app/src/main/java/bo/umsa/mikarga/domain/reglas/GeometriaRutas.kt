package bo.umsa.mikarga.domain.reglas

import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.ParametrosRuta
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Calculos geometricos basicos sobre coordenadas, sin librerias externas. */
object GeometriaRutas {
    /** Distancia Haversine entre dos puntos, en metros. */
    fun distanciaMetros(
        origen: Coordenada,
        destino: Coordenada,
    ): Double {
        val lat1 = Math.toRadians(origen.latitud)
        val lat2 = Math.toRadians(destino.latitud)
        val deltaLat = lat2 - lat1
        val deltaLng = Math.toRadians(destino.longitud - origen.longitud)
        val a =
            sin(deltaLat / 2).pow(2) +
                cos(lat1) * cos(lat2) * sin(deltaLng / 2).pow(2)
        val longitud = 2 * atan2(sqrt(a), sqrt(1.0 - a))
        return ParametrosRuta.RADIO_TIERRA_METROS * longitud
    }

    /** Distancia minima desde un punto a cualquier tramo del trazado, en metros. */
    fun distanciaAPolilinea(
        punto: Coordenada,
        trazado: List<Coordenada>,
    ): Double {
        if (trazado.isEmpty()) return Double.MAX_VALUE
        if (trazado.size == 1) return distanciaMetros(punto, trazado.first())
        var menor = Double.MAX_VALUE
        for (indice in 0 until trazado.size - 1) {
            val distancia = distanciaASegmento(punto, trazado[indice], trazado[indice + 1])
            if (distancia < menor) menor = distancia
        }
        return menor
    }

    /**
     * Parte del trazado vial entre la posicion actual y la siguiente parada.
     * Si el trazado es solo una linea recta, devuelve origen y destino.
     */
    fun subtrazado(
        origen: Coordenada,
        destino: Coordenada,
        trazado: List<Coordenada>,
    ): List<Coordenada> {
        if (trazado.size < 3) return listOf(origen, destino)
        val indiceOrigen = indiceMasCercano(origen, trazado)
        val indiceDestino = indiceMasCercano(destino, trazado)
        if (indiceDestino <= indiceOrigen) return listOf(origen, destino)
        val resultado = mutableListOf(origen)
        resultado.addAll(trazado.subList(indiceOrigen + 1, indiceDestino + 1))
        if (resultado.last() != destino) resultado.add(destino)
        return resultado
    }

    private fun indiceMasCercano(
        punto: Coordenada,
        trazado: List<Coordenada>,
    ): Int =
        trazado.indices.minByOrNull { indice ->
            distanciaMetros(punto, trazado[indice])
        } ?: 0

    private fun distanciaASegmento(
        punto: Coordenada,
        inicio: Coordenada,
        fin: Coordenada,
    ): Double {
        val latReferencia = Math.toRadians((punto.latitud + inicio.latitud + fin.latitud) / 3)
        val metrosPorGradoLatitud = 111_320.0
        val factorLng = cos(latReferencia)
        val px = punto.longitud * metrosPorGradoLatitud * factorLng
        val py = punto.latitud * metrosPorGradoLatitud
        val ax = inicio.longitud * metrosPorGradoLatitud * factorLng
        val ay = inicio.latitud * metrosPorGradoLatitud
        val bx = fin.longitud * metrosPorGradoLatitud * factorLng
        val by = fin.latitud * metrosPorGradoLatitud
        val dx = bx - ax
        val dy = by - ay
        val denominador = dx * dx + dy * dy
        if (denominador == 0.0) return distanciaMetros(punto, inicio)
        val t = (((px - ax) * dx + (py - ay) * dy) / denominador).coerceIn(0.0, 1.0)
        val proyectado =
            Coordenada(
                latitud = (ay + t * dy) / metrosPorGradoLatitud,
                longitud = (ax + t * dx) / (metrosPorGradoLatitud * factorLng),
            )
        return distanciaMetros(punto, proyectado)
    }
}
