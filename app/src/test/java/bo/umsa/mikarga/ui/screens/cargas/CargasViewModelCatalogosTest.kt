package bo.umsa.mikarga.ui.screens.cargas

import bo.umsa.mikarga.Fixtures
import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.usecase.CalcularRutaUseCase
import bo.umsa.mikarga.domain.usecase.CambiarEstadoCargaUseCase
import bo.umsa.mikarga.domain.usecase.CrearCargaUseCase
import bo.umsa.mikarga.domain.usecase.ListarCargasUseCase
import bo.umsa.mikarga.domain.usecase.ListarConductoresUseCase
import bo.umsa.mikarga.domain.usecase.ListarEstablecimientosUseCase
import bo.umsa.mikarga.domain.usecase.ListarPedidosUseCase
import bo.umsa.mikarga.domain.usecase.ListarProductosUseCase
import bo.umsa.mikarga.domain.usecase.ListarVehiculosUseCase
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

/** Un catalogo que falla no debe ocultar los pedidos aprobados de logistica. */
@OptIn(ExperimentalCoroutinesApi::class)
class CargasViewModelCatalogosTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val listarCargas = mockk<ListarCargasUseCase>()
    private val listarPedidos = mockk<ListarPedidosUseCase>()
    private val listarEstablecimientos = mockk<ListarEstablecimientosUseCase>()
    private val listarProductos = mockk<ListarProductosUseCase>()
    private val listarVehiculos = mockk<ListarVehiculosUseCase>()
    private val listarConductores = mockk<ListarConductoresUseCase>()
    private val crearCarga = mockk<CrearCargaUseCase>()
    private val cambiarEstado = mockk<CambiarEstadoCargaUseCase>()
    private val calcularRuta = mockk<CalcularRutaUseCase>()

    @Test
    fun `un fallo al listar conductores no oculta los pedidos aprobados`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val pedido =
                Pedido(
                    id = "ped-1",
                    storeId = Fixtures.TIENDA_ID,
                    items = emptyList(),
                    estado = EstadoPedido.APROBADO,
                    creadoEnEpochSegundos = 1L,
                )
            coEvery { listarCargas() } returns emptyList()
            coEvery { listarPedidos() } returns listOf(pedido)
            coEvery { listarEstablecimientos() } returns emptyList()
            coEvery { listarProductos() } returns emptyList()
            coEvery { listarVehiculos() } returns emptyList()
            coEvery { listarConductores() } throws
                ErrorDominio(CodigoError.SIN_PERMISO, "Se requiere el rol admin.")

            val viewModel =
                CargasViewModel(
                    listarCargas,
                    listarPedidos,
                    listarEstablecimientos,
                    listarProductos,
                    listarVehiculos,
                    listarConductores,
                    crearCarga,
                    cambiarEstado,
                    calcularRuta,
                )

            viewModel.inicializar()
            advanceUntilIdle()

            assertEquals(listOf(pedido), viewModel.estado.value.pedidos)
            assertEquals(emptyList<Usuario>(), viewModel.estado.value.conductores)
            assertEquals("Se requiere el rol admin.", viewModel.estado.value.error)
            assertFalse(viewModel.estado.value.cargando)
        }
}
