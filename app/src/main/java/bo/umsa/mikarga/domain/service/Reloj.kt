package bo.umsa.mikarga.domain.service

/** Abstraccion del reloj para medir tiempos de calculo en pruebas. */
interface Reloj {
    fun ahoraMillis(): Long

    fun ahoraEpochSegundos(): Long = ahoraMillis() / 1_000L
}
