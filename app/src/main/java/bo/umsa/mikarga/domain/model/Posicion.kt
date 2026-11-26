package bo.umsa.mikarga.domain.model

/**
 * Posicion GPS capturada durante un recorrido activo.
 * Se almacena localmente (offline-first) y se sincroniza con el backend.
 */
data class Posicion(
    val id: Long = 0,
    val cargaId: String,
    val latitud: Double,
    val longitud: Double,
    val timestamp: Long,
    val sincronizada: Boolean = false,
)
