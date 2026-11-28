package bo.umsa.mikarga.ui.screens.pedidos

import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.Fixtures
import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.usecase.AjustarCantidadPedidoUseCase
import bo.umsa.mikarga.domain.usecase.AprobarPedidoUseCase
import bo.umsa.mikarga.domain.usecase.CrearPedidoUseCase
import bo.umsa.mikarga.domain.usecase.ListarEstablecimientosUseCase
import bo.umsa.mikarga.domain.usecase.ListarMisPedidosUseCase
import bo.umsa.mikarga.domain.usecase.ListarPedidosUseCase
import bo.umsa.mikarga.domain.usecase.ListarProductosUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Pruebas del flujo tienda -> logistica en el ViewModel compartido. */
@OptIn(ExperimentalCoroutinesApi::class)
class PedidosViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val listarPedidos = mockk<ListarPedidosUseCase>()
    private val listarMisPedidos = mockk<ListarMisPedidosUseCase>()
    private val listarProductos = mockk<ListarProductosUseCase>()
    private val listarEstablecimientos = mockk<ListarEstablecimientosUseCase>()
    private val crearPedido = mockk<CrearPedidoUseCase>()
    private val ajustarCantidad = mockk<AjustarCantidadPedidoUseCase>()
    private val aprobarPedido = mockk<AprobarPedidoUseCase>()
    private lateinit var viewModel: PedidosViewModel

    private fun crearViewModel() =
        PedidosViewModel(
            listarPedidos,
            listarMisPedidos,
            listarProductos,
            listarEstablecimientos,
            crearPedido,
            ajustarCantidad,
            aprobarPedido,
        )

    @Test
    fun `la tienda ve solo sus pedidos`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubListados()
            coEvery { listarMisPedidos(Fixtures.TIENDA_ID) } returns listOf(A1Fixtures.pedidoSolicitud)

            viewModel = crearViewModel()
            viewModel.inicializar(Fixtures.TIENDA_ID, true)
            advanceUntilIdle()

            assertEquals(1, viewModel.estado.value.pedidos.size)
            coVerify(exactly = 1) { listarMisPedidos(Fixtures.TIENDA_ID) }
            coVerify(exactly = 0) { listarPedidos() }
        }

    @Test
    fun `logistica ve todas las solicitudes`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubListados()
            coEvery { listarPedidos() } returns listOf(A1Fixtures.pedidoSolicitud)

            viewModel = crearViewModel()
            viewModel.inicializar(null, false)
            advanceUntilIdle()

            assertEquals(1, viewModel.estado.value.pedidos.size)
            coVerify(exactly = 1) { listarPedidos() }
        }

    @Test
    fun `envia una solicitud con las cantidades elegidas`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubListados()
            coEvery { crearPedido(any(), any()) } returns A1Fixtures.pedidoSolicitud

            viewModel = crearViewModel()
            viewModel.inicializar(Fixtures.TIENDA_ID, true)
            advanceUntilIdle()
            viewModel.abrirCrear()
            viewModel.cambiarCantidadNueva(A1Fixtures.PRODUCTO_ID, 4)
            viewModel.cambiarCantidadNueva("otro-producto", 0)
            viewModel.guardarNuevo()
            advanceUntilIdle()

            coVerify {
                crearPedido(
                    Fixtures.TIENDA_ID,
                    match { items -> items.size == 1 && items[0].cantidad == 4 },
                )
            }
            assertFalse(viewModel.estado.value.formularioAbierto)
            assertTrue(
                viewModel.estado.value.mensaje
                    .orEmpty()
                    .contains("enviado"),
            )
        }

    @Test
    fun `ajusta cantidades antes de aprobar`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubListados()
            coEvery { listarPedidos() } returns listOf(A1Fixtures.pedidoSolicitud)
            coEvery { ajustarCantidad(any(), any(), any()) } returns A1Fixtures.pedidoSolicitud

            viewModel = crearViewModel()
            viewModel.inicializar(null, false)
            advanceUntilIdle()
            viewModel.abrirAjustar(A1Fixtures.pedidoSolicitud)
            viewModel.cambiarCantidadEdicion(A1Fixtures.PRODUCTO_ID, 12)
            viewModel.guardarAjustes()
            advanceUntilIdle()

            coVerify { ajustarCantidad(A1Fixtures.PEDIDO_ID, A1Fixtures.PRODUCTO_ID, 12) }
            assertNull(viewModel.estado.value.editandoId)
        }

    @Test
    fun `aprueba una solicitud tras confirmacion`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubListados()
            coEvery { listarPedidos() } returns listOf(A1Fixtures.pedidoSolicitud)
            coEvery { aprobarPedido(A1Fixtures.PEDIDO_ID) } returns A1Fixtures.pedidoAprobado

            viewModel = crearViewModel()
            viewModel.inicializar(null, false)
            advanceUntilIdle()
            viewModel.solicitarAprobacion(A1Fixtures.pedidoSolicitud)
            assertTrue(viewModel.estado.value.aprobacionPendiente != null)

            viewModel.confirmarAprobacion()
            advanceUntilIdle()

            assertEquals(
                EstadoPedido.APROBADO,
                viewModel.estado.value.pedidos
                    .first()
                    .estado,
            )
            assertNull(viewModel.estado.value.aprobacionPendiente)
        }

    private fun stubListados() {
        coEvery { listarPedidos() } returns emptyList()
        coEvery { listarMisPedidos(any()) } returns emptyList()
        coEvery { listarProductos() } returns listOf(A1Fixtures.leche)
        coEvery { listarEstablecimientos() } returns listOf(A1Fixtures.tienda)
    }
}
