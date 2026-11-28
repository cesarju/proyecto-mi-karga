package bo.umsa.mikarga.domain.model

import java.util.UUID

/**
 * Posicion GPS capturada durante un recorrido activo.
 * Se almacena SIEMPRE primero en Room (offline-first) y luego se sincroniza.
 * [clientId] es el identificador idempotente generado en el dispositivo.
 */
data class Posicion(
    val id: Long = 0,
    val cargaId: String,
    val latitud: Double,
    val longitud: Double,
    val timestamp: Long,
    val clientId: String = UUID.randomUUID().toString(),
    val sincronizada: Boolean = false,
)
