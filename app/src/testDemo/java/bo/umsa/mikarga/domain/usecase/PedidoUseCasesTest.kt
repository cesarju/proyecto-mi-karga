package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.Fixtures
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.ItemPedidoNuevo
import bo.umsa.mikarga.domain.repository.PedidoRepository
import bo.umsa.mikarga.domain.repository.ProductoRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Flujo de solicitud de tienda, ajuste y aprobacion de logistica. */
@OptIn(ExperimentalCoroutinesApi::class)
class PedidoUseCasesTest {
    private val pedidos = mockk<PedidoRepository>()
    private val productos = mockk<ProductoRepository>()

    @Test
    fun `crea solicitud consolidando cantidades y congelando datos del catalogo`() =
        runTest {
            coEvery { productos.listar() } returns listOf(A1Fixtures.leche)
            coEvery { pedidos.crear(any()) } answers { firstArg() }

            val pedido =
                CrearPedidoUseCase(pedidos, productos)(
                    Fixtures.TIENDA_ID,
                    listOf(
                        ItemPedidoNuevo(A1Fixtures.PRODUCTO_ID, 1),
                        ItemPedidoNuevo(A1Fixtures.PRODUCTO_ID, 2),
                    ),
                )

            assertEquals(EstadoPedido.SOLICITUD, pedido.estado)
            assertEquals(1, pedido.items.size)
            assertEquals(3, pedido.items[0].cantidad)
            assertEquals(A1Fixtures.leche.nombre, pedido.items[0].nombreProducto)
            assertEquals(A1Fixtures.leche.pesoKg, pedido.items[0].pesoUnitarioKg, DELTA)
        }

    @Test
    fun `rechaza pedido con producto deshabilitado o cantidad invalida`() =
        runTest {
            coEvery { productos.listar() } returns
                listOf(A1Fixtures.leche, A1Fixtures.lecheInactiva)
            val caso = CrearPedidoUseCase(pedidos, productos)

            val deshabilitado =
                errorDe {
                    caso(
                        Fixtures.TIENDA_ID,
                        listOf(ItemPedidoNuevo(A1Fixtures.lecheInactiva.id, 1)),
                    )
                }
            val cantidad =
                errorDe {
                    caso(
                        Fixtures.TIENDA_ID,
                        listOf(ItemPedidoNuevo(A1Fixtures.PRODUCTO_ID, 0)),
                    )
                }
            val vacio = errorDe { caso(Fixtures.TIENDA_ID, emptyList()) }

            assertTrue(deshabilitado.message.orEmpty().contains("deshabilitado"))
            assertEquals(CodigoError.VALIDACION, cantidad.codigo)
            assertEquals(CodigoError.VALIDACION, vacio.codigo)
            coVerify(exactly = 0) { pedidos.crear(any()) }
        }

    @Test
    fun `logistica ajusta cantidades de una solicitud`() =
        runTest {
            coEvery { pedidos.obtener(A1Fixtures.PEDIDO_ID) } returns A1Fixtures.pedidoSolicitud
            coEvery { pedidos.actualizar(any()) } answers { firstArg() }

            val ajustado =
                AjustarCantidadPedidoUseCase(pedidos)(
                    A1Fixtures.PEDIDO_ID,
                    A1Fixtures.PRODUCTO_ID,
                    25,
                )

            assertEquals(25, ajustado.items[0].cantidad)
            assertEquals(EstadoPedido.SOLICITUD, ajustado.estado)
        }

    @Test
    fun `no permite ajustar un pedido ya aprobado`() =
        runTest {
            coEvery { pedidos.obtener(A1Fixtures.PEDIDO_ID) } returns A1Fixtures.pedidoAprobado

            val error =
                errorDe {
                    AjustarCantidadPedidoUseCase(pedidos)(
                        A1Fixtures.PEDIDO_ID,
                        A1Fixtures.PRODUCTO_ID,
                        5,
                    )
                }

            assertEquals(CodigoError.VALIDACION, error.codigo)
            coVerify(exactly = 0) { pedidos.actualizar(any()) }
        }

    @Test
    fun `aprueba una solicitud y marca la fecha de aprobacion`() =
        runTest {
            coEvery { pedidos.obtener(A1Fixtures.PEDIDO_ID) } returns A1Fixtures.pedidoSolicitud
            coEvery { pedidos.actualizar(any()) } answers { firstArg() }

            val aprobado = AprobarPedidoUseCase(pedidos)(A1Fixtures.PEDIDO_ID)

            assertEquals(EstadoPedido.APROBADO, aprobado.estado)
            assertNotNull(aprobado.aprobadoEnEpochSegundos)
        }

    @Test
    fun `rechaza una solicitud y no permite aprobarla dos veces`() =
        runTest {
            coEvery { pedidos.obtener(A1Fixtures.PEDIDO_ID) } returnsMany
                listOf(A1Fixtures.pedidoSolicitud, A1Fixtures.pedidoAprobado)
            coEvery { pedidos.actualizar(any()) } answers { firstArg() }

            val rechazado = RechazarPedidoUseCase(pedidos)(A1Fixtures.PEDIDO_ID)
            assertEquals(EstadoPedido.RECHAZADO, rechazado.estado)

            val error = errorDe { AprobarPedidoUseCase(pedidos)(A1Fixtures.PEDIDO_ID) }
            assertEquals(CodigoError.VALIDACION, error.codigo)
        }

    @Test
    fun `lista solo los pedidos de la tienda autenticada`() =
        runTest {
            coEvery { pedidos.listarPorTienda(Fixtures.TIENDA_ID) } returns
                listOf(A1Fixtures.pedidoAprobado)

            val misPedidos =
                ListarMisPedidosUseCase(pedidos)(Fixtures.TIENDA_ID)

            assertEquals(1, misPedidos.size)
            assertEquals(Fixtures.TIENDA_ID, misPedidos[0].storeId)
        }

    private suspend fun errorDe(accion: suspend () -> Unit): ErrorDominio {
        try {
            accion()
        } catch (error: ErrorDominio) {
            return error
        }
        throw AssertionError("Se esperaba un ErrorDominio")
    }

    private companion object {
        const val DELTA = 0.001
    }
}
