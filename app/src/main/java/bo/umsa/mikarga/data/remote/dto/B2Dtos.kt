package bo.umsa.mikarga.data.remote.dto

import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.CategoriaProducto
import bo.umsa.mikarga.domain.model.Establecimiento
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.EventoCarga
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.Producto
import bo.umsa.mikarga.domain.model.TipoEstablecimiento
import bo.umsa.mikarga.domain.model.Vehiculo
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.DateTimeException
import java.time.Instant
import java.time.OffsetDateTime

/** Fila de public.products devuelta por PostgREST. */
@Serializable
data class ProductoDto(
    @SerialName("id") val id: String,
    @SerialName("external_id") val externalId: String? = null,
    @SerialName("name") val nombre: String,
    @SerialName("category") val categoria: String,
    @SerialName("unit") val unidad: String,
    @SerialName("weight_kg") val pesoKg: Double,
    @SerialName("price_bs") val precioBs: Double = 0.0,
    @SerialName("active") val activo: Boolean = true,
) {
    fun aDominio(): Producto =
        Producto(
            id = externalId ?: id,
            nombre = nombre,
            categoria = categoriaDesdeCodigo(categoria),
            unidad = unidad,
            pesoKg = pesoKg,
            precioBs = precioBs,
            activo = activo,
        )
}

/** Cuerpo de escritura de un producto. El id lo genera la base de datos. */
@Serializable
data class ProductoEscrituraDto(
    @SerialName("external_id") val externalId: String,
    @SerialName("name") val nombre: String,
    @SerialName("category") val categoria: String,
    @SerialName("unit") val unidad: String,
    @SerialName("weight_kg") val pesoKg: Double,
    @SerialName("price_bs") val precioBs: Double,
    @SerialName("active") val activo: Boolean,
)

/** Fila de public.stores devuelta por PostgREST. */
@Serializable
data class EstablecimientoDto(
    @SerialName("id") val id: String,
    @SerialName("external_id") val externalId: String? = null,
    @SerialName("name") val nombre: String,
    @SerialName("type") val tipo: String,
    @SerialName("address") val direccion: String,
    @SerialName("lat") val latitud: Double,
    @SerialName("lng") val longitud: Double,
    @SerialName("active") val activo: Boolean = true,
) {
    fun aDominio(): Establecimiento =
        Establecimiento(
            id = externalId ?: id,
            nombre = nombre,
            tipo = tipoDesdeCodigo(tipo),
            direccion = direccion,
            latitud = latitud,
            longitud = longitud,
            activo = activo,
        )
}

/** Cuerpo de escritura de un establecimiento. */
@Serializable
data class EstablecimientoEscrituraDto(
    @SerialName("external_id") val externalId: String,
    @SerialName("name") val nombre: String,
    @SerialName("type") val tipo: String,
    @SerialName("address") val direccion: String,
    @SerialName("lat") val latitud: Double,
    @SerialName("lng") val longitud: Double,
    @SerialName("active") val activo: Boolean,
)

/** Fila de public.vehicles devuelta por PostgREST o por b2_vehicle_status. */
@Serializable
data class VehiculoDto(
    @SerialName("id") val id: String,
    @SerialName("external_id") val externalId: String? = null,
    @SerialName("plate") val placa: String,
    @SerialName("model") val modelo: String,
    @SerialName("capacity_kg") val capacidadKg: Double,
    @SerialName("status") val estado: String = "available",
) {
    fun aDominio(): Vehiculo =
        Vehiculo(
            id = externalId ?: id,
            placa = placa,
            modelo = modelo,
            capacidadKg = capacidadKg,
            estado = estadoVehiculoDesdeCodigo(estado),
        )
}

/** Cuerpo de escritura de un vehiculo por parte de administracion. */
@Serializable
data class VehiculoEscrituraDto(
    @SerialName("external_id") val externalId: String,
    @SerialName("plate") val placa: String,
    @SerialName("model") val modelo: String,
    @SerialName("capacity_kg") val capacidadKg: Double,
)

/** Producto embebido en una linea de pedido (select de PostgREST). */
@Serializable
data class ProductoPedidoDto(
    @SerialName("external_id") val externalId: String? = null,
    @SerialName("name") val nombre: String = "",
    @SerialName("weight_kg") val pesoKg: Double = 0.0,
)

/** Linea de public.order_items con el producto embebido. */
@Serializable
data class ItemPedidoDto(
    @SerialName("product_id") val productoId: String,
    @SerialName("qty") val cantidad: Int,
    @SerialName("products") val producto: ProductoPedidoDto? = null,
) {
    fun aDominio(): ItemPedido =
        ItemPedido(
            productoId = producto?.externalId ?: productoId,
            nombreProducto = producto?.nombre.orEmpty(),
            cantidad = cantidad,
            pesoUnitarioKg = producto?.pesoKg ?: 0.0,
        )
}

/** Fila de public.orders con order_items embebidos. */
@Serializable
data class PedidoDto(
    @SerialName("id") val id: String,
    @SerialName("external_id") val externalId: String? = null,
    @SerialName("store_id") val storeId: String,
    @SerialName("status") val estado: String,
    @SerialName("created_at") val creadoEn: String? = null,
    @SerialName("approved_at") val aprobadoEn: String? = null,
    @SerialName("received_at") val recibidoEn: String? = null,
    @SerialName("order_items") val items: List<ItemPedidoDto>? = null,
) {
    fun aDominio(): Pedido =
        Pedido(
            id = externalId ?: id,
            storeId = storeId,
            items = items.orEmpty().map { it.aDominio() },
            estado = estadoPedidoDesdeCodigo(estado),
            creadoEnEpochSegundos = creadoEn.aEpochSegundos() ?: 0L,
            aprobadoEnEpochSegundos = aprobadoEn.aEpochSegundos(),
            recibidoEnEpochSegundos = recibidoEn.aEpochSegundos(),
        )
}

/** Pedido resumido embebido en una carga. */
@Serializable
data class PedidoCargaDto(
    @SerialName("id") val id: String,
    @SerialName("external_id") val externalId: String? = null,
)

/** Evento del historial (public.load_events) embebido en una carga. */
@Serializable
data class EventoCargaDto(
    @SerialName("status") val estado: String,
    @SerialName("detail") val detalle: String = "",
    @SerialName("created_at") val creadoEn: String? = null,
) {
    fun aDominio(): EventoCarga =
        EventoCarga(
            estado = estadoCargaDesdeCodigo(estado),
            fechaEpochSegundos = creadoEn.aEpochSegundos() ?: 0L,
            detalle = detalle,
        )
}

/** Fila de public.loads con pedidos e historial embebidos. */
@Serializable
data class CargaDto(
    @SerialName("id") val id: String,
    @SerialName("external_id") val externalId: String? = null,
    @SerialName("vehicle_id") val vehiculoId: String? = null,
    @SerialName("driver_id") val conductorId: String? = null,
    @SerialName("status") val estado: String,
    @SerialName("created_at") val creadaEn: String? = null,
    @SerialName("orders") val pedidos: List<PedidoCargaDto>? = null,
    @SerialName("load_events") val eventos: List<EventoCargaDto>? = null,
) {
    fun aDominio(): Carga =
        Carga(
            id = externalId ?: id,
            pedidoIds = pedidos.orEmpty().map { it.externalId ?: it.id },
            vehiculoId = vehiculoId,
            conductorId = conductorId,
            estado = estadoCargaDesdeCodigo(estado),
            creadaEnEpochSegundos = creadaEn.aEpochSegundos() ?: 0L,
            historial = eventos.orEmpty().map { it.aDominio() },
        )
}

/** Item enviado a las RPC de pedidos. */
@Serializable
data class ItemPedidoRpc(
    @SerialName("productId") val productoId: String,
    @SerialName("qty") val cantidad: Int,
)

/** Los nombres JSON conservan los parametros de las funciones de PostgreSQL. */
@Serializable
data class CargaAsignarRpc(
    @SerialName("p_order_ids") val pOrderIds: List<String>,
    @SerialName("p_vehicle_id") val pVehicleId: String,
    @SerialName("p_driver_id") val pDriverId: String,
    @SerialName("p_external_id") val pExternalId: String? = null,
)

@Serializable
data class PedidoCrearRpc(
    @SerialName("p_store_id") val pStoreId: String,
    @SerialName("p_items") val pItems: List<ItemPedidoRpc>,
    @SerialName("p_external_id") val pExternalId: String? = null,
)

@Serializable
data class PedidoActualizarRpc(
    @SerialName("p_order_id") val pOrderId: String,
    @SerialName("p_status") val pStatus: String,
    @SerialName("p_items") val pItems: List<ItemPedidoRpc>? = null,
    @SerialName("p_approved_at") val pApprovedAt: String? = null,
    @SerialName("p_received_at") val pReceivedAt: String? = null,
)

@Serializable
data class CargaEstadoRpc(
    @SerialName("p_load_id") val pLoadId: String,
    @SerialName("p_status") val pStatus: String,
)

@Serializable
data class VehiculoEstadoRpc(
    @SerialName("p_vehicle_id") val pVehicleId: String,
    @SerialName("p_status") val pStatus: String,
)

@Serializable
data class ActivoDto(
    val active: Boolean,
)

/** Convierte un instante ISO-8601 de PostgREST a epoch segundos. */
internal fun String?.aEpochSegundos(): Long? {
    val valor = this ?: return null
    return try {
        Instant.parse(valor).epochSecond
    } catch (_: DateTimeException) {
        try {
            OffsetDateTime.parse(valor).toInstant().epochSecond
        } catch (_: DateTimeException) {
            null
        }
    }
}

private fun categoriaDesdeCodigo(codigo: String): CategoriaProducto =
    when (codigo.lowercase()) {
        "leche" -> CategoriaProducto.LECHE
        "yogurt", "yogur" -> CategoriaProducto.YOGUR
        "queso" -> CategoriaProducto.QUESO
        "mantequilla" -> CategoriaProducto.MANTEQUILLA
        "crema" -> CategoriaProducto.CREMA
        else -> CategoriaProducto.OTRO
    }

private fun tipoDesdeCodigo(codigo: String): TipoEstablecimiento =
    when (codigo.lowercase()) {
        "supermarket" -> TipoEstablecimiento.SUPERMERCADO
        "distributor" -> TipoEstablecimiento.DISTRIBUIDORA
        else -> TipoEstablecimiento.TIENDA
    }

private fun estadoVehiculoDesdeCodigo(codigo: String): EstadoVehiculo =
    when (codigo.lowercase()) {
        "assigned" -> EstadoVehiculo.ASIGNADO
        "out_of_service" -> EstadoVehiculo.FUERA_DE_SERVICIO
        else -> EstadoVehiculo.DISPONIBLE
    }

private fun estadoPedidoDesdeCodigo(codigo: String): EstadoPedido =
    when (codigo.lowercase()) {
        "approved" -> EstadoPedido.APROBADO
        "rejected" -> EstadoPedido.RECHAZADO
        "delivered" -> EstadoPedido.ENTREGADO
        "partial" -> EstadoPedido.ENTREGADO_PARCIAL
        "delivery_failed" -> EstadoPedido.ENTREGADO_FALLIDO
        "received" -> EstadoPedido.RECIBIDO
        else -> EstadoPedido.SOLICITUD
    }

private fun estadoCargaDesdeCodigo(codigo: String): EstadoCarga =
    when (codigo.lowercase()) {
        "prepared" -> EstadoCarga.PREPARED
        "assigned" -> EstadoCarga.ASSIGNED
        "in_transit" -> EstadoCarga.IN_TRANSIT
        "completed" -> EstadoCarga.COMPLETED
        "cancelled" -> EstadoCarga.CANCELLED
        else -> EstadoCarga.PENDING
    }
