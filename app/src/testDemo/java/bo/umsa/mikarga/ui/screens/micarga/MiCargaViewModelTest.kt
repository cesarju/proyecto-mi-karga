package bo.umsa.mikarga.ui.screens.micarga

import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.usecase.ListarEstablecimientosUseCase
import bo.umsa.mikarga.domain.usecase.ListarPedidosUseCase
import bo.umsa.mikarga.domain.usecase.ListarProductosUseCase
import bo.umsa.mikarga.domain.usecase.ListarVehiculosUseCase
import bo.umsa.mikarga.domain.usecase.MiCargaUseCase
import io.mockk.coEvery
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

/** Vista de solo lectura de la carga asignada al conductor. */
@OptIn(ExperimentalCoroutinesApi::class)
class MiCargaViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val miCarga = mockk<MiCargaUseCase>()
    private val listarPedidos = mockk<ListarPedidosUseCase>()
    private val listarProductos = mockk<ListarProductosUseCase>()
    private val listarEstablecimientos = mockk<ListarEstablecimientosUseCase>()
    private val listarVehiculos = mockk<ListarVehiculosUseCase>()
    private lateinit var viewModel: MiCargaViewModel

    private fun crearViewModel() =
        MiCargaViewModel(
            miCarga,
            listarPedidos,
            listarProductos,
            listarEstablecimientos,
            listarVehiculos,
        )

    @Test
    fun `muestra estado vacio si el conductor no tiene carga`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { miCarga(A1Fixtures.CONDUCTOR_ID) } returns null

            viewModel = crearViewModel()
            viewModel.cargar(A1Fixtures.CONDUCTOR_ID)
            advanceUntilIdle()

            val estado = viewModel.estado.value
            assertNull(estado.carga)
            assertTrue(estado.pedidos.isEmpty())
            assertFalse(estado.cargando)
        }

    @Test
    fun `muestra productos, cantidades y establecimientos de la carga`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { miCarga(A1Fixtures.CONDUCTOR_ID) } returns A1Fixtures.carga()
            coEvery { listarPedidos() } returns listOf(A1Fixtures.pedidoAprobado)
            coEvery { listarProductos() } returns listOf(A1Fixtures.leche)
            coEvery { listarEstablecimientos() } returns listOf(A1Fixtures.tienda)
            coEvery { listarVehiculos() } returns listOf(A1Fixtures.vehiculo)

            viewModel = crearViewModel()
            viewModel.cargar(A1Fixtures.CONDUCTOR_ID)
            advanceUntilIdle()

            val estado = viewModel.estado.value
            assertEquals("car-001", estado.carga?.id)
            assertEquals(1, estado.pedidos.size)
            assertEquals(A1Fixtures.tienda.nombre, estado.pedidos[0].establecimiento)
            assertEquals(A1Fixtures.tienda.direccion, estado.pedidos[0].direccion)
            assertEquals(10, estado.pedidos[0].items[0].cantidad)
            assertEquals(10.0, estado.pesoKg, DELTA)
            assertEquals(A1Fixtures.vehiculo.placa, estado.vehiculoPlaca)
        }

    @Test
    fun `limpia el mensaje de error al consumirlo`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { miCarga(A1Fixtures.CONDUCTOR_ID) } returns A1Fixtures.carga()
            coEvery { listarPedidos() } returns emptyList()
            coEvery { listarProductos() } returns emptyList()
            coEvery { listarEstablecimientos() } returns emptyList()
            coEvery { listarVehiculos() } returns emptyList()

            viewModel = crearViewModel()
            viewModel.cargar(A1Fixtures.CONDUCTOR_ID)
            advanceUntilIdle()
            viewModel.consumirMensaje()

            assertNull(viewModel.estado.value.error)
        }

    private companion object {
        const val DELTA = 0.001
    }
}
