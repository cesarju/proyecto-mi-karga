package bo.umsa.mikarga.ui.common

import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.MotivoCambio
import java.util.Locale
import kotlin.math.roundToInt

/** Formatos de texto compartidos por las pantallas de rutas. */
fun Double.formatearKm(): String = "%.2f km".format(Locale.US, this)

/** ETA legible: minutos o horas con minutos. */
fun Int.formatearEta(): String =
    if (this < 60) {
        "$this min"
    } else {
        val horas = this / 60
        val minutos = this % 60
        if (minutos == 0) "$horas h" else "$horas h $minutos min"
    }

fun EstadoParada.etiqueta(): String =
    when (this) {
        EstadoParada.PENDIENTE -> "Pendiente"
        EstadoParada.EN_CURSO -> "En curso"
        EstadoParada.ENTREGADA -> "Entregada"
    }

fun MotivoCambio.etiqueta(): String =
    when (this) {
        MotivoCambio.DESVIO -> "Desvio detectado"
        MotivoCambio.INCIDENCIA_GRAVE -> "Incidencia grave"
        MotivoCambio.CAMBIO_CARGA -> "Carga modificada"
        MotivoCambio.TRAFICO -> "Trafico simulado"
        MotivoCambio.ELECCION_ALTERNATIVA -> "Ruta alternativa elegida"
    }

/** Porcentaje de avance de una ruta a partir de sus paradas. */
fun avanceRuta(
    entregadas: Int,
    totales: Int,
): Float = if (totales == 0) 0f else (entregadas.toFloat() / totales.toFloat()).coerceIn(0f, 1f)

/** Minutos redondeados para mostrar distancias largas sin decimales. */
fun Double.minutosRedondeados(): Int = (this * 60).roundToInt()
