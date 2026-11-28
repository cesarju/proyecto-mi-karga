package bo.umsa.mikarga.domain.reglas

import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.Ruta

/** Interpolacion lineal sobre el trazado para simular el movimiento del vehiculo. */
object InterpoladorRuta {
    /** Longitud total del trazado en metros. */
    fun distanciaTotalMetros(ruta: Ruta): Double {
        val puntos = ruta.trazado
        if (puntos.size < 2) return 0.0
        var total = 0.0
        for (indice in 0 until puntos.size - 1) {
            total += GeometriaRutas.distanciaMetros(puntos[indice], puntos[indice + 1])
        }
        return total
    }

    /** Punto del trazado a [distanciaMetros] desde la planta. */
    fun puntoEn(
        ruta: Ruta,
        distanciaMetros: Double,
    ): Coordenada {
        val puntos = ruta.trazado
        if (puntos.isEmpty()) return ruta.planta
        if (puntos.size == 1 || distanciaMetros <= 0.0) return puntos.first()
        var restante = distanciaMetros
        for (indice in 0 until puntos.size - 1) {
            val desde = puntos[indice]
            val hasta = puntos[indice + 1]
            val tramo = GeometriaRutas.distanciaMetros(desde, hasta)
            if (restante <= tramo) {
                val fraccion = if (tramo == 0.0) 0.0 else (restante / tramo).coerceIn(0.0, 1.0)
                return interpolar(desde, hasta, fraccion)
            }
            restante -= tramo
        }
        return puntos.last()
    }

    private fun interpolar(
        desde: Coordenada,
        hasta: Coordenada,
        fraccion: Double,
    ): Coordenada =
        Coordenada(
            latitud = desde.latitud + (hasta.latitud - desde.latitud) * fraccion,
            longitud = desde.longitud + (hasta.longitud - desde.longitud) * fraccion,
        )
}
