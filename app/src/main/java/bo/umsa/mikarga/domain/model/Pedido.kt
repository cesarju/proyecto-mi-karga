package bo.umsa.mikarga.domain.model

/** Estados del pedido en el flujo tienda -> logistica. */
enum class EstadoPedido(
    val etiqueta: String,
) {
    SOLICITUD("Solicitud"),
    APROBADO("Aprobado"),
    RECHAZADO("Rechazado"),
    ENTREGADO("Entregado"),
    ENTREGADO_PARCIAL("Entregado parcial"),
    ENTREGADO_FALLIDO("Entregado fallido"),
    RECIBIDO("Recibido"),
}

/** Linea de pedido con datos congelados al momento de la solicitud. */
data class ItemPedido(
    val productoId: String,
    val nombreProducto: String,
    val cantidad: Int,
    val pesoUnitarioKg: Double,
)

/** Producto y cantidad elegidos por la tienda antes de crear el pedido. */
data class ItemPedidoNuevo(
    val productoId: String,
    val cantidad: Int,
)

/** Pedido de una tienda. Solo los aprobados pueden entrar en una carga. */
data class Pedido(
    val id: String,
    val storeId: String,
    val items: List<ItemPedido>,
    val estado: EstadoPedido,
    val creadoEnEpochSegundos: Long,
    val aprobadoEnEpochSegundos: Long? = null,
    val recibidoEnEpochSegundos: Long? = null,
    val recibidoPor: String? = null,
)
