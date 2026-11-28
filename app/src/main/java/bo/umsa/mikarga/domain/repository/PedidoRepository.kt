package bo.umsa.mikarga.domain.repository

import bo.umsa.mikarga.domain.model.Pedido

/** Pedidos de tienda y solicitudes revisadas por logistica. */
interface PedidoRepository {
    suspend fun listar(): List<Pedido>

    suspend fun obtener(id: String): Pedido?

    suspend fun listarPorTienda(storeId: String): List<Pedido>

    suspend fun crear(pedido: Pedido): Pedido

    suspend fun actualizar(pedido: Pedido): Pedido
}
