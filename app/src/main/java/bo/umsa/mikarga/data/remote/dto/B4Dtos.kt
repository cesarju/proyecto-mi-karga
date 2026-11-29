package bo.umsa.mikarga.data.remote.dto

import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

/** Item enviado a `b4_apply_delivery`; cantidades acordadas con la tienda. */
@Serializable
data class ItemEntregaDto(
    val orderItemId: String? = null,
    val orderId: String? = null,
    val productId: String? = null,
    val qtyDelivered: Int,
    val qtyPending: Int,
)

/** Confirmacion idempotente de una entrega. */
@Serializable
data class EntregaSyncRequestDto(
    val clientId: String,
    val stopId: String,
    val status: String,
    val items: List<ItemEntregaDto> = emptyList(),
    val receivedBy: String? = null,
    val evidencePath: String? = null,
    val signaturePath: String? = null,
)

@Serializable
data class EntregaSyncResultadoDto(
    val id: String? = null,
    val duplicate: Boolean = false,
    val status: String? = null,
)

@Serializable
data class IncidenciaSyncRequestDto(
    val clientId: String,
    val routeId: String,
    val type: String,
    val severity: String,
    val description: String,
    val deliveryClientId: String? = null,
    val position: CoordenadaDto? = null,
)

@Serializable
data class StoreConfirmRequestDto(
    val orderId: String,
    val receivedBy: String,
)

@Serializable
data class DeviceTokenRequestDto(
    val token: String,
    @EncodeDefault val action: String = "register",
)

@Serializable
data class EntregaHistorialDto(
    val id: String,
    val status: String,
    val receivedBy: String? = null,
    val createdAt: String? = null,
    val loadId: String? = null,
    val storeId: String? = null,
    val seq: Int? = null,
    val eta: String? = null,
    val evidenceUrl: String? = null,
    val signatureUrl: String? = null,
)

@Serializable
data class HistorialEntregasDto(
    val deliveries: List<EntregaHistorialDto> = emptyList(),
)

@Serializable
data class ConductorActivoDto(
    val driverId: String,
    val driverName: String? = null,
    val loadId: String? = null,
    val routeId: String? = null,
    val version: Int = 1,
    val nextStopId: String? = null,
    val nextStoreId: String? = null,
    val eta: String? = null,
)

@Serializable
data class SupervisionDto(
    val drivers: List<ConductorActivoDto> = emptyList(),
)

/** Traduccion de enums del dominio al contrato del backend B4. */
fun ResultadoEntrega.codigoB4(): String =
    when (this) {
        ResultadoEntrega.COMPLETA -> "completed"
        ResultadoEntrega.PARCIAL -> "partial"
        ResultadoEntrega.FALLIDA -> "failed"
    }

fun SeveridadIncidencia.codigoB4(): String =
    when (this) {
        SeveridadIncidencia.BAJA -> "low"
        SeveridadIncidencia.MEDIA -> "medium"
        SeveridadIncidencia.ALTA -> "high"
        SeveridadIncidencia.CRITICA -> "critical"
    }

fun TipoIncidencia.codigoB4(): String =
    when (this) {
        TipoIncidencia.ESTABLECIMIENTO_CERRADO -> "establecimiento_cerrado"
        TipoIncidencia.PRODUCTO_DANADO -> "producto_danado"
        TipoIncidencia.PRODUCTO_FALTANTE -> "producto_faltante"
        TipoIncidencia.TRAFICO -> "retraso"
        TipoIncidencia.FALLA_MECANICA -> "falla_mecanica"
    }

fun String.aResultadoEntregaB4(): ResultadoEntrega =
    when (this) {
        "partial" -> ResultadoEntrega.PARCIAL
        "failed" -> ResultadoEntrega.FALLIDA
        else -> ResultadoEntrega.COMPLETA
    }
