package bo.umsa.mikarga.ui.screens.entregas

/** Cantidad entregada tras sumar [delta], siempre entre cero y lo esperado. */
internal fun ajustarEntregada(
    actual: Int,
    delta: Int,
    esperada: Int,
): Int = (actual + delta).coerceIn(0, esperada)
