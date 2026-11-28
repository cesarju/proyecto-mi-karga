package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.domain.model.CategoriaProducto
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.TipoEstablecimiento
import java.time.Instant

/** Codigos de los enums de PostgreSQL usados por PostgREST y las RPC. */
internal fun CategoriaProducto.codigo(): String =
    when (this) {
        CategoriaProducto.LECHE -> "leche"
        CategoriaProducto.YOGUR -> "yogurt"
        CategoriaProducto.QUESO -> "queso"
        CategoriaProducto.MANTEQUILLA -> "mantequilla"
        CategoriaProducto.CREMA -> "crema"
        CategoriaProducto.OTRO -> "otro"
    }

internal fun TipoEstablecimiento.codigo(): String =
    when (this) {
        TipoEstablecimiento.TIENDA -> "store"
        TipoEstablecimiento.SUPERMERCADO -> "supermarket"
        TipoEstablecimiento.DISTRIBUIDORA -> "distributor"
    }

internal fun EstadoVehiculo.codigo(): String =
    when (this) {
        EstadoVehiculo.DISPONIBLE -> "available"
        EstadoVehiculo.ASIGNADO -> "assigned"
        EstadoVehiculo.FUERA_DE_SERVICIO -> "out_of_service"
    }

internal fun EstadoPedido.codigo(): String =
    when (this) {
        EstadoPedido.SOLICITUD -> "requested"
        EstadoPedido.APROBADO -> "approved"
        EstadoPedido.RECHAZADO -> "rejected"
        EstadoPedido.ENTREGADO -> "delivered"
        EstadoPedido.ENTREGADO_PARCIAL -> "partial"
        EstadoPedido.ENTREGADO_FALLIDO -> "delivery_failed"
        EstadoPedido.RECIBIDO -> "received"
    }

internal fun EstadoCarga.codigo(): String =
    when (this) {
        EstadoCarga.PENDING -> "pending"
        EstadoCarga.PREPARED -> "prepared"
        EstadoCarga.ASSIGNED -> "assigned"
        EstadoCarga.IN_TRANSIT -> "in_transit"
        EstadoCarga.COMPLETED -> "completed"
        EstadoCarga.CANCELLED -> "cancelled"
    }

/** Formato ISO-8601 esperado por los parametros timestamptz de las RPC. */
internal fun Long?.aIsoOpcional(): String? = this?.let { Instant.ofEpochSecond(it).toString() }

/** Filtro PostgREST por external_id. */
internal fun String.comoFiltro(): String = "eq.$this"
