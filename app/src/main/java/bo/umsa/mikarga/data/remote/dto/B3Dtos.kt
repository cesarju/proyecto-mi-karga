package bo.umsa.mikarga.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Posicion enviada a la Edge Function `positions`.
 * Los nombres respetan el contrato JSON de B3: camelCase en rutas y snake_case
 * en los identificadores de posicion que el backend acepta como alias.
 */
@Serializable
data class PosicionSincronizarDto(
    @SerialName("client_id") val clientId: String,
    @SerialName("route_id") val routeId: String,
    val lat: Double,
    val lng: Double,
    val speed: Double? = null,
    @SerialName("recorded_at") val recordedAt: String,
)

/** Lote de posiciones; el backend confirma una por client_id. */
@Serializable
data class PosicionLoteDto(
    val positions: List<PosicionSincronizarDto>,
)

/** Respuesta de `positions` (individual o por lote). */
@Serializable
data class PosicionSyncResultadoDto(
    val id: String? = null,
    val clientId: String? = null,
    val duplicate: Boolean = false,
    val saved: Int? = null,
    val duplicates: Int? = null,
    val results: List<PosicionSyncResultadoDto> = emptyList(),
)

/** Parada devuelta por los endpoints de rutas. */
@Serializable
data class ParadaRemoteDto(
    val id: String,
    val establishmentId: String,
    val seq: Int,
    val distanceMeters: Double = 0.0,
    val eta: String? = null,
    val status: String = "pending",
)

/** Respuesta comun de los endpoints de rutas (camelCase del backend). */
@Serializable
data class RutaRemoteDto(
    val order: List<ParadaRemoteDto> = emptyList(),
    val totalKm: Double = 0.0,
    val etaMinutes: Int = 0,
    val trafficUnavailable: Boolean = true,
    val version: Int? = null,
    val reason: String? = null,
    val recalculated: Boolean? = null,
    val calcMs: Long? = null,
    val alternatives: List<RutaRemoteDto> = emptyList(),
)

/** Solicitud de optimizacion: una parada por establecimiento. */
@Serializable
data class OptimizarRutaRequestDto(
    val plant: CoordenadaDto,
    val stops: List<ParadaSolicitudDto>,
)

@Serializable
data class ParadaSolicitudDto(
    val establishmentId: String,
    val lat: Double,
    val lng: Double,
)

@Serializable
data class CoordenadaDto(
    val lat: Double,
    val lng: Double,
)

/** Solicitud de recalculo; el backend decide si el cambio es relevante. */
@Serializable
data class RecalcularRutaRequestDto(
    @SerialName("route_id") val routeId: String,
    val position: CoordenadaDto,
    val positions: List<CoordenadaDto>,
    @SerialName("high_severity_incident") val highSeverityIncident: Boolean = false,
    @SerialName("load_changed") val loadChanged: Boolean = false,
)
