package bo.umsa.mikarga.ui.screens.cargas

import bo.umsa.mikarga.ui.components.TonoEstado

private const val UMBRAL_ALTO = 0.7
private const val UMBRAL_CRITICO = 0.9

/** Tono de la barra de peso: holgado, cerca del limite o por encima de la capacidad. */
fun nivelOcupacion(
    pesoKg: Double,
    capacidadKg: Double,
): TonoEstado {
    if (capacidadKg <= 0.0) return TonoEstado.NEUTRO
    val ocupacion = pesoKg / capacidadKg
    return when {
        ocupacion > 1.0 -> TonoEstado.PELIGRO
        ocupacion > UMBRAL_CRITICO -> TonoEstado.ERROR
        ocupacion > UMBRAL_ALTO -> TonoEstado.ADVERTENCIA
        else -> TonoEstado.EXITO
    }
}
