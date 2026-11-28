package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.repository.PedidoRepository
import bo.umsa.mikarga.domain.service.Reloj
import javax.inject.Inject

/** Pedidos de una tienda que ya fueron entregados por el conductor. */
class ListarPedidosEntregadosUseCase
    @Inject
    constructor(
        private val repositorio: PedidoRepository,
    ) {
        suspend operator fun invoke(storeId: String): List<Pedido> =
            repositorio
                .listarPorTienda(storeId)
                .filter { it.estado in ESTADOS_ENTREGADOS }
                .sortedByDescending { it.aprobadoEnEpochSegundos ?: it.creadoEnEpochSegundos }

        companion object {
            val ESTADOS_ENTREGADOS =
                setOf(
                    EstadoPedido.ENTREGADO,
                    EstadoPedido.ENTREGADO_PARCIAL,
                    EstadoPedido.ENTREGADO_FALLIDO,
                )
        }
    }

/** Confirma la recepcion solo sobre pedidos propios y ya entregados. */
class ConfirmarRecepcionUseCase
    @Inject
    constructor(
        private val repositorio: PedidoRepository,
        private val reloj: Reloj,
    ) {
        suspend operator fun invoke(
            pedidoId: String,
            storeId: String,
            recibidoPor: String? = null,
        ): Pedido {
            val pedido =
                repositorio.obtener(pedidoId)
                    ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro el pedido.")
            validarRecepcion(pedido, storeId)
            return repositorio.actualizar(
                pedido.copy(
                    estado = EstadoPedido.RECIBIDO,
                    recibidoEnEpochSegundos = reloj.ahoraEpochSegundos(),
                    recibidoPor = recibidoPor ?: storeId,
                ),
            )
        }

        private fun validarRecepcion(
            pedido: Pedido,
            storeId: String,
        ) {
            if (pedido.storeId != storeId) {
                throw ErrorDominio(CodigoError.SIN_PERMISO, "Solo puedes confirmar tus propios pedidos.")
            }
            if (pedido.estado !in ListarPedidosEntregadosUseCase.ESTADOS_ENTREGADOS) {
                throw ErrorDominio(CodigoError.VALIDACION, "El pedido todavia no fue entregado.")
            }
        }
    }
