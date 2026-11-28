package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.repository.PedidoRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Pedidos en memoria del flavor demo. */
@Singleton
class FakePedidoRepository
    @Inject
    constructor() : PedidoRepository {
        private val pedidos = DemoDatos.pedidos.toMutableList()
        private val bloqueo = Mutex()

        override suspend fun listar(): List<Pedido> = bloqueo.withLock { pedidos.sortedByDescending { it.creadoEnEpochSegundos } }

        override suspend fun obtener(id: String): Pedido? = bloqueo.withLock { pedidos.firstOrNull { it.id == id } }

        override suspend fun listarPorTienda(storeId: String): List<Pedido> =
            bloqueo.withLock {
                pedidos
                    .filter { it.storeId == storeId }
                    .sortedByDescending { it.creadoEnEpochSegundos }
            }

        override suspend fun crear(pedido: Pedido): Pedido =
            bloqueo.withLock {
                val nuevo = pedido.copy(id = pedido.id.ifBlank { UUID.randomUUID().toString() })
                pedidos.add(0, nuevo)
                nuevo
            }

        override suspend fun actualizar(pedido: Pedido): Pedido =
            bloqueo.withLock {
                val indice =
                    pedidos.indexOfFirst { it.id == pedido.id }.takeIf { it >= 0 }
                        ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro el pedido.")
                pedidos[indice] = pedido
                pedido
            }
    }
