package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.data.remote.SupabaseErrores
import bo.umsa.mikarga.data.remote.dto.ItemPedidoRpc
import bo.umsa.mikarga.data.remote.dto.PedidoActualizarRpc
import bo.umsa.mikarga.data.remote.dto.PedidoCrearRpc
import bo.umsa.mikarga.data.remote.dto.StoreConfirmRequestDto
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.repository.PedidoRepository
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Pedidos contra Supabase: lectura PostgREST y escrituras por RPC validadas. */
@Singleton
class PedidoRepositoryImpl
    @Inject
    constructor(
        private val api: MiKargaApi,
        private val json: Json,
    ) : PedidoRepository {
        override suspend fun listar(): List<Pedido> =
            ejecutar {
                api.listarPedidos().map { it.aDominio() }
            }

        override suspend fun obtener(id: String): Pedido? =
            ejecutar {
                api.obtenerPedido(filtro = id.comoFiltro()).firstOrNull()?.aDominio()
            }

        override suspend fun listarPorTienda(storeId: String): List<Pedido> =
            ejecutar {
                api.listarPedidosPorTienda(filtro = storeId.comoFiltro()).map { it.aDominio() }
            }

        override suspend fun crear(pedido: Pedido): Pedido =
            ejecutar {
                val creado =
                    api.crearPedido(
                        PedidoCrearRpc(
                            pStoreId = pedido.storeId,
                            pItems = pedido.items.aRpc(),
                            pExternalId = pedido.id,
                        ),
                    )
                hidratar(creado.externalId ?: creado.id, creado.aDominio())
            }

        override suspend fun actualizar(pedido: Pedido): Pedido =
            ejecutar {
                // La confirmacion de tienda usa la RPC B4: valida dueno y estado en RLS.
                if (pedido.estado == EstadoPedido.RECIBIDO) {
                    val respuesta =
                        api.confirmarRecepcion(
                            StoreConfirmRequestDto(
                                orderId = pedido.id,
                                receivedBy = pedido.recibidoPor ?: pedido.storeId,
                            ),
                        )
                    if (!respuesta.isSuccessful) {
                        throw SupabaseErrores.mapear(HttpException(respuesta), json)
                    }
                    return@ejecutar hidratar(pedido.id, pedido)
                }
                val actualizado =
                    api.actualizarPedido(
                        PedidoActualizarRpc(
                            pOrderId = pedido.id,
                            pStatus = pedido.estado.codigo(),
                            pItems =
                                if (pedido.estado == EstadoPedido.SOLICITUD) {
                                    pedido.items.aRpc()
                                } else {
                                    null
                                },
                            pApprovedAt = pedido.aprobadoEnEpochSegundos.aIsoOpcional(),
                            pReceivedAt = pedido.recibidoEnEpochSegundos.aIsoOpcional(),
                        ),
                    )
                hidratar(actualizado.externalId ?: actualizado.id, actualizado.aDominio())
            }

        /** La respuesta de una RPC no trae relaciones; se leen con PostgREST. */
        private suspend fun hidratar(
            id: String,
            respuesta: Pedido,
        ): Pedido = api.obtenerPedido(filtro = id.comoFiltro()).firstOrNull()?.aDominio() ?: respuesta

        private fun List<ItemPedido>.aRpc(): List<ItemPedidoRpc> = map { ItemPedidoRpc(it.productoId, it.cantidad) }

        private suspend fun <T> ejecutar(bloque: suspend () -> T): T =
            try {
                bloque()
            } catch (e: HttpException) {
                throw SupabaseErrores.mapear(e, json)
            } catch (e: IOException) {
                throw SupabaseErrores.sinConexion(e)
            } catch (e: SerializationException) {
                throw SupabaseErrores.respuestaInvalida(e)
            }
    }
