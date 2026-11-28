package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.model.ItemPedidoNuevo
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.Producto
import bo.umsa.mikarga.domain.repository.PedidoRepository
import bo.umsa.mikarga.domain.repository.ProductoRepository
import javax.inject.Inject

/** Lista todas las solicitudes (vista de logistica). */
class ListarPedidosUseCase
    @Inject
    constructor(
        private val repositorio: PedidoRepository,
    ) {
        suspend operator fun invoke(): List<Pedido> = repositorio.listar()
    }

/** Historial de pedidos de la tienda autenticada. */
class ListarMisPedidosUseCase
    @Inject
    constructor(
        private val repositorio: PedidoRepository,
    ) {
        suspend operator fun invoke(storeId: String): List<Pedido> = repositorio.listarPorTienda(storeId)
    }

/**
 * La tienda crea una SOLICITUD. Los productos deshabilitados no pueden entrar
 * en pedidos nuevos y las cantidades se consolidan por producto.
 */
class CrearPedidoUseCase
    @Inject
    constructor(
        private val repositorio: PedidoRepository,
        private val productos: ProductoRepository,
    ) {
        suspend operator fun invoke(
            storeId: String,
            itemsSolicitados: List<ItemPedidoNuevo>,
        ): Pedido {
            val tienda = validarTexto(storeId, "La tienda")
            if (itemsSolicitados.isEmpty()) {
                throw ErrorDominio(CodigoError.VALIDACION, "Agrega al menos un producto al pedido.")
            }
            val catalogo = productos.listar().associateBy { it.id }
            val cantidades =
                itemsSolicitados.groupBy { it.productoId }.mapValues { (_, items) ->
                    items.sumOf { it.cantidad }
                }
            val items =
                cantidades.map { (productoId, cantidad) ->
                    construirItem(catalogo, productoId, cantidad)
                }
            return repositorio.crear(
                Pedido(
                    id = nuevoId("ped"),
                    storeId = tienda,
                    items = items,
                    estado = EstadoPedido.SOLICITUD,
                    creadoEnEpochSegundos = ahoraEpochSegundos(),
                ),
            )
        }

        private fun construirItem(
            catalogo: Map<String, Producto>,
            productoId: String,
            cantidad: Int,
        ): ItemPedido {
            validarCantidadPositiva(cantidad)
            val producto = obtenerProductoActivo(catalogo, productoId)
            return ItemPedido(
                productoId = producto.id,
                nombreProducto = producto.nombre,
                cantidad = cantidad,
                pesoUnitarioKg = producto.pesoKg,
            )
        }

        private fun obtenerProductoActivo(
            catalogo: Map<String, Producto>,
            productoId: String,
        ): Producto {
            val producto =
                catalogo[productoId]
                    ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "El producto seleccionado no existe.")
            if (!producto.activo) {
                throw ErrorDominio(
                    CodigoError.VALIDACION,
                    "El producto ${producto.nombre} esta deshabilitado y no puede usarse en nuevos pedidos.",
                )
            }
            return producto
        }
    }

/** Logistica ajusta cantidades de una solicitud que aun no fue aprobada. */
class AjustarCantidadPedidoUseCase
    @Inject
    constructor(
        private val repositorio: PedidoRepository,
    ) {
        suspend operator fun invoke(
            pedidoId: String,
            productoId: String,
            cantidad: Int,
        ): Pedido {
            validarCantidadPositiva(cantidad)
            val pedido = obtenerSolicitud(pedidoId)
            val actualizados =
                pedido.items.map { item ->
                    if (item.productoId == productoId) item.copy(cantidad = cantidad) else item
                }
            return repositorio.actualizar(pedido.copy(items = actualizados))
        }

        private suspend fun obtenerSolicitud(pedidoId: String): Pedido {
            val pedido =
                repositorio.obtener(pedidoId)
                    ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro el pedido.")
            if (pedido.estado != EstadoPedido.SOLICITUD) {
                throw ErrorDominio(CodigoError.VALIDACION, "Solo se pueden ajustar pedidos en solicitud.")
            }
            return pedido
        }
    }

/** Aprueba una solicitud para que pueda entrar en una carga. */
class AprobarPedidoUseCase
    @Inject
    constructor(
        private val repositorio: PedidoRepository,
    ) {
        suspend operator fun invoke(pedidoId: String): Pedido {
            val pedido =
                repositorio.obtener(pedidoId)
                    ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro el pedido.")
            if (pedido.estado != EstadoPedido.SOLICITUD) {
                throw ErrorDominio(CodigoError.VALIDACION, "El pedido ya fue revisado.")
            }
            return repositorio.actualizar(
                pedido.copy(
                    estado = EstadoPedido.APROBADO,
                    aprobadoEnEpochSegundos = ahoraEpochSegundos(),
                ),
            )
        }
    }

/** Rechaza una solicitud que no se va a servir. */
class RechazarPedidoUseCase
    @Inject
    constructor(
        private val repositorio: PedidoRepository,
    ) {
        suspend operator fun invoke(pedidoId: String): Pedido {
            val pedido =
                repositorio.obtener(pedidoId)
                    ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro el pedido.")
            if (pedido.estado != EstadoPedido.SOLICITUD) {
                throw ErrorDominio(CodigoError.VALIDACION, "El pedido ya fue revisado.")
            }
            return repositorio.actualizar(pedido.copy(estado = EstadoPedido.RECHAZADO))
        }
    }

internal fun ahoraEpochSegundos(): Long = System.currentTimeMillis() / MILISENGUNDOS

private fun validarCantidadPositiva(cantidad: Int) {
    if (cantidad <= 0) {
        throw ErrorDominio(CodigoError.VALIDACION, "La cantidad debe ser mayor a cero.")
    }
}

private const val MILISENGUNDOS = 1000L
