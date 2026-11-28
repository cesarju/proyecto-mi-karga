package bo.umsa.mikarga.domain.reglas

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.Producto
import kotlin.math.round

/** Calculo central del peso de pedidos y cargas. */
object CalculadoraPeso {
    /** Peso total de las lineas de un pedido (cantidad por peso unitario). */
    fun pesoItems(items: List<ItemPedido>): Double = items.sumOf { it.cantidad.toDouble() * it.pesoUnitarioKg }.redondear()

    /**
     * Peso de varios pedidos usando el catalogo vigente. Las lineas ya tienen
     * el peso congelado, pero el catalogo permite recalcular si cambio.
     */
    fun pesoPedidos(
        pedidos: List<Pedido>,
        productos: List<Producto>,
    ): Double {
        val pesosPorProducto = productos.associate { it.id to it.pesoKg }
        return pedidos
            .sumOf { pedido ->
                pedido.items.sumOf { item ->
                    val peso =
                        pesosPorProducto[item.productoId]
                            ?: throw ErrorDominio(
                                CodigoError.NO_ENCONTRADO,
                                "No se encontro el producto ${item.nombreProducto} en el catalogo.",
                            )
                    item.cantidad.toDouble() * peso
                }
            }.redondear()
    }

    private fun Double.redondear(): Double = round(this * MIL) / MIL

    private const val MIL = 1000.0
}
