package bo.umsa.mikarga.domain.reglas

import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.PenalizacionTrafico
import bo.umsa.mikarga.domain.model.SolicitudParada
import kotlin.math.ceil

/** Optimizacion local del orden de visita mediante Vecino Mas Cercano. */
object MotorVecinoMasCercano {
    /**
     * Ordena las paradas desde [inicio]. Con [alternativa] elige el segundo
     * vecino mas cercano en el primer paso, para evitar el tramo congestionado.
     */
    fun ordenar(
        inicio: Coordenada,
        solicitudes: List<SolicitudParada>,
        velocidadKmH: Double,
        ordenInicial: Int = 1,
        distanciaInicialKm: Double = 0.0,
        minutosExtraIniciales: Int = 0,
        alternativa: Boolean = false,
        penalizacion: PenalizacionTrafico? = null,
    ): List<ParadaRuta> {
        val velocidad = if (velocidadKmH <= 0.0) 1.0 else velocidadKmH
        val pendientes = solicitudes.toMutableList()
        val resultado = mutableListOf<ParadaRuta>()
        var actual = inicio
        var acumuladoKm = distanciaInicialKm
        var minutosExtra = minutosExtraIniciales

        while (pendientes.isNotEmpty()) {
            val primero = esPrimerPaso(resultado)
            val elegida = elegirSiguiente(actual, pendientes, alternativa && primero)
            pendientes.remove(elegida)
            val distanciaKm = redondear(GeometriaRutas.distanciaMetros(actual, elegida.coordenada) / 1_000.0)
            acumuladoKm = redondear(acumuladoKm + distanciaKm)
            if (penalizacion != null && esTramoPenalizado(actual, elegida.coordenada, penalizacion)) {
                minutosExtra += penalizacion.minutosExtra
            }
            val eta = ceil(acumuladoKm / velocidad * 60.0).toInt() + minutosExtra
            resultado +=
                ParadaRuta(
                    id = "par-${ordenInicial + resultado.size}-${elegida.establecimientoId}",
                    establecimientoId = elegida.establecimientoId,
                    nombre = elegida.nombre,
                    direccion = elegida.direccion,
                    coordenada = elegida.coordenada,
                    orden = ordenInicial + resultado.size,
                    distanciaDesdeAnteriorKm = distanciaKm,
                    distanciaAcumuladaKm = acumuladoKm,
                    etaMinutosAcumulado = eta,
                )
            actual = elegida.coordenada
        }
        return resultado
    }

    private fun esPrimerPaso(resultado: List<ParadaRuta>): Boolean = resultado.isEmpty()

    private fun elegirSiguiente(
        actual: Coordenada,
        pendientes: List<SolicitudParada>,
        usarSegundo: Boolean,
    ): SolicitudParada {
        val ordenadas =
            pendientes.sortedBy { GeometriaRutas.distanciaMetros(actual, it.coordenada) }
        if (!usarSegundo || ordenadas.size < 2) return ordenadas.first()
        return ordenadas[1]
    }

    private fun esTramoPenalizado(
        desde: Coordenada,
        hasta: Coordenada,
        penalizacion: PenalizacionTrafico,
    ): Boolean =
        GeometriaRutas.distanciaMetros(desde, penalizacion.tramo.desde) <= 1.0 &&
            GeometriaRutas.distanciaMetros(hasta, penalizacion.tramo.hasta) <= 1.0

    private fun redondear(valor: Double): Double = kotlin.math.round(valor * 1_000.0) / 1_000.0
}
