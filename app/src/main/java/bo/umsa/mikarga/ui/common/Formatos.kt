package bo.umsa.mikarga.ui.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Formatea kilogramos para la barra de progreso y las tarjetas. */
fun Double.formatearKg(): String =
    if (this % UNO == 0.0) {
        "${this.toLong()} kg"
    } else {
        "%.2f kg".format(Locale.US, this)
    }

/** Fecha corta del historial de pedidos y cargas. */
fun Long.formatearFecha(): String = SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("es-BO")).format(Date(this * MILISENGUNDOS))

private const val UNO = 1.0
private const val MILISENGUNDOS = 1000L
