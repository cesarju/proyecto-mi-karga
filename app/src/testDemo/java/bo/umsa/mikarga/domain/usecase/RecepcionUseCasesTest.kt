package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.A2Fixtures
import bo.umsa.mikarga.data.fake.DemoDatos
import bo.umsa.mikarga.data.fake.FakePedidoRepository
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoPedido
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reglas de la bandeja de recepcion de la tienda. */
@OptIn(ExperimentalCoroutinesApi::class)
class RecepcionUseCasesTest {
    private val reloj = A2Fixtures.RelojFijo(9_000L)
    private val pedidos = FakePedidoRepository()

    @Test
    fun `la tienda solo ve sus pedidos ya entregados`() =
        runTest {
            val original = pedidos.obtener("ped-demo-001")!!
            pedidos.actualizar(original.copy(estado = EstadoPedido.ENTREGADO))
            pedidos.actualizar(
                pedidos.obtener("ped-demo-003")!!.copy(estado = EstadoPedido.ENTREGADO_PARCIAL),
            )

            val visibles = ListarPedidosEntregadosUseCase(pedidos)(DemoDatos.STORE_ID)

            assertEquals(1, visibles.size)
            assertEquals("ped-demo-001", visibles.first().id)
        }

    @Test
    fun `confirmar recepcion cambia el estado y guarda la fecha`() =
        runTest {
            val original = pedidos.obtener("ped-demo-001")!!
            pedidos.actualizar(original.copy(estado = EstadoPedido.ENTREGADO_PARCIAL))

            val recibido =
                ConfirmarRecepcionUseCase(pedidos, reloj)(
                    pedidoId = original.id,
                    storeId = DemoDatos.STORE_ID,
                )

            assertEquals(EstadoPedido.RECIBIDO, recibido.estado)
            assertEquals(9L, recibido.recibidoEnEpochSegundos)
            assertEquals(DemoDatos.STORE_ID, recibido.recibidoPor)
            assertEquals(EstadoPedido.RECIBIDO, pedidos.obtener(original.id)?.estado)
        }

    @Test
    fun `confirmar recepcion registra quien recibio el pedido`() =
        runTest {
            val original = pedidos.obtener("ped-demo-001")!!
            pedidos.actualizar(original.copy(estado = EstadoPedido.ENTREGADO))

            val recibido =
                ConfirmarRecepcionUseCase(pedidos, reloj)(
                    pedidoId = original.id,
                    storeId = DemoDatos.STORE_ID,
                    recibidoPor = "uid_store_001",
                )

            assertEquals("uid_store_001", recibido.recibidoPor)
            assertEquals("uid_store_001", pedidos.obtener(original.id)?.recibidoPor)
        }

    @Test
    fun `una tienda no confirma pedidos ajenos`() =
        runTest {
            val original = pedidos.obtener("ped-demo-001")!!
            pedidos.actualizar(original.copy(estado = EstadoPedido.ENTREGADO))
            val error =
                runCatching {
                    ConfirmarRecepcionUseCase(pedidos, reloj)(original.id, "otra-tienda")
                }.exceptionOrNull()
            check(error is ErrorDominio) { "Se esperaba ErrorDominio" }
            assertEquals(CodigoError.SIN_PERMISO, error.codigo)
            assertEquals(EstadoPedido.ENTREGADO, pedidos.obtener(original.id)?.estado)
        }

    @Test
    fun `un pedido aun no entregado no se recibe`() =
        runTest {
            val error =
                runCatching {
                    ConfirmarRecepcionUseCase(pedidos, reloj)("ped-demo-001", DemoDatos.STORE_ID)
                }.exceptionOrNull()
            check(error is ErrorDominio) { "Se esperaba ErrorDominio" }
            assertEquals(CodigoError.VALIDACION, error.codigo)
            assertTrue(error.message.orEmpty().contains("entregado"))
        }

    @Test
    fun `un pedido recibido desaparece de la bandeja de entregados`() =
        runTest {
            val original = pedidos.obtener("ped-demo-001")!!
            pedidos.actualizar(original.copy(estado = EstadoPedido.ENTREGADO))
            ConfirmarRecepcionUseCase(pedidos, reloj)(original.id, DemoDatos.STORE_ID)

            assertTrue(ListarPedidosEntregadosUseCase(pedidos)(DemoDatos.STORE_ID).isEmpty())
        }
}
