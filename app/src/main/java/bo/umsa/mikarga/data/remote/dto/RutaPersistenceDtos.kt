package bo.umsa.mikarga.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Fila de `public.routes` con la carga y las paradas embebidas (PostgREST). */
@Serializable
data class RutaFilaDto(
    @SerialName("id") val id: String,
    @SerialName("external_id") val externalId: String? = null,
    @SerialName("load_id") val loadId: String? = null,
    @SerialName("status") val status: String = "planned",
    @SerialName("version") val version: Int = 1,
    @SerialName("total_km") val totalKm: Double = 0.0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("loads") val carga: RutaCargaFilaDto? = null,
    @SerialName("route_stops") val paradas: List<ParadaFilaDto> = emptyList(),
)

/** Datos de la carga necesarios para reconstruir la ruta en el dispositivo. */
@Serializable
data class RutaCargaFilaDto(
    @SerialName("external_id") val externalId: String? = null,
    @SerialName("driver_id") val driverId: String? = null,
)

/** Fila de `public.route_stops` con la tienda embebida. */
@Serializable
data class ParadaFilaDto(
    @SerialName("id") val id: String,
    @SerialName("store_id") val storeId: String,
    @SerialName("seq") val seq: Int,
    @SerialName("eta") val eta: String? = null,
    @SerialName("status") val status: String = "pending",
    @SerialName("stores") val tienda: ParadaTiendaFilaDto? = null,
)

/** Tienda embebida en una parada; aporta nombre, direccion y coordenadas. */
@Serializable
data class ParadaTiendaFilaDto(
    @SerialName("external_id") val externalId: String? = null,
    @SerialName("name") val nombre: String = "",
    @SerialName("address") val direccion: String = "",
    @SerialName("lat") val latitud: Double = 0.0,
    @SerialName("lng") val longitud: Double = 0.0,
)

/** Geometria vial devuelta por `routes/geometry`, con fallback a linea recta. */
@Serializable
data class TrazadoRutaDto(
    @SerialName("available") val disponible: Boolean = false,
    @SerialName("points") val puntos: List<CoordenadaDto> = emptyList(),
    @SerialName("encodedPolyline") val polilinea: String = "",
    @SerialName("fallback") val esFallback: Boolean = true,
)

/** Par store UUID / external_id para resolver las paradas antes de escribir. */
@Serializable
data class TiendaIdDto(
    @SerialName("id") val id: String,
    @SerialName("external_id") val externalId: String? = null,
)

/** Escritura de la cabecera de ruta por PostgREST (logistica/admin). */
@Serializable
data class RutaEscrituraDto(
    @SerialName("external_id") val externalId: String,
    @SerialName("load_id") val loadId: String,
    @SerialName("status") val status: String = "planned",
    @SerialName("version") val version: Int = 1,
    @SerialName("total_km") val totalKm: Double = 0.0,
)

/** Actualizacion parcial de la cabecera; los campos nulos no se envian. */
@Serializable
data class RutaActualizacionDto(
    @SerialName("status") val status: String? = null,
    @SerialName("version") val version: Int? = null,
    @SerialName("total_km") val totalKm: Double? = null,
)

/** Escritura de una parada; `eta` es ISO-8601 absoluto. */
@Serializable
data class ParadaEscrituraDto(
    @SerialName("route_id") val routeId: String,
    @SerialName("store_id") val storeId: String,
    @SerialName("seq") val seq: Int,
    @SerialName("eta") val eta: String? = null,
    @SerialName("status") val status: String = "pending",
)

/** Actualizacion del orden, ETA y estado de una parada ya persistida. */
@Serializable
data class ParadaActualizacionDto(
    @SerialName("seq") val seq: Int? = null,
    @SerialName("eta") val eta: String? = null,
    @SerialName("status") val status: String? = null,
)
