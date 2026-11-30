package bo.umsa.mikarga.ui.screens.cargas

import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.Fixtures
import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.EstadoCarga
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

/** Pruebas de listado, formulario con peso vivo y transiciones del ViewModel. */
@OptIn(ExperimentalCoroutinesApi::class)
class CargasViewModelTest {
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
    private lateinit var viewModel: CargasViewModel

    private fun crearViewModel() =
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

    @Test
    fun `carga listas y catalogos al inicializar`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubListados()

            viewModel = crearViewModel()
            viewModel.inicializar()
            advanceUntilIdle()

            assertEquals(1, viewModel.estado.value.cargas.size)
            assertEquals(1, viewModel.estado.value.pedidos.size)
            assertEquals(1, viewModel.estado.value.vehiculos.size)
            assertEquals(1, viewModel.estado.value.conductores.size)
            assertFalse(viewModel.estado.value.cargando)
        }

    @Test
    fun `calcula peso y capacidad en tiempo real`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubListados()

            viewModel = crearViewModel()
            viewModel.inicializar()
            advanceUntilIdle()
            viewModel.abrirCrear()
            viewModel.alternarPedido(A1Fixtures.PEDIDO_ID)
            viewModel.seleccionarVehiculo(A1Fixtures.VEHICULO_ID)
            viewModel.seleccionarConductor(A1Fixtures.CONDUCTOR_ID)

            assertEquals(10.0, viewModel.pesoFormulario(), DELTA)
            assertEquals(100.0, viewModel.capacidadFormulario(), DELTA)
            assertEquals(0.1f, viewModel.progresoFormulario(), DELTA_F)
        }

    @Test
    fun `crea la carga con la seleccion del formulario`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubListados()
            coEvery { crearCarga(any(), any(), any()) } returns A1Fixtures.carga()
            coEvery { calcularRuta(any()) } returns mockk()

            viewModel = crearViewModel()
            viewModel.inicializar()
            advanceUntilIdle()
            viewModel.abrirCrear()
            viewModel.alternarPedido(A1Fixtures.PEDIDO_ID)
            viewModel.seleccionarVehiculo(A1Fixtures.VEHICULO_ID)
            viewModel.seleccionarConductor(A1Fixtures.CONDUCTOR_ID)
            viewModel.guardar()
            advanceUntilIdle()

            coVerify {
                crearCarga(
                    listOf(A1Fixtures.PEDIDO_ID),
                    A1Fixtures.VEHICULO_ID,
                    A1Fixtures.CONDUCTOR_ID,
                )
            }
            assertNull(viewModel.estado.value.formulario)
            assertEquals(
                "Carga creada y asignada. Ruta calculada.",
                viewModel.estado.value.mensaje,
            )
            coVerify { calcularRuta(A1Fixtures.carga().id) }
        }

    @Test
    fun `muestra destinos permitidos y confirma transicion`() =
        runTest(mainDispatcherRule.testDispatcher) {
            stubListados()
            val original = A1Fixtures.carga()
            val enTransito = A1Fixtures.carga(estado = EstadoCarga.IN_TRANSIT)
            var llamadas = 0
            coEvery { listarCargas() } answers {
                if (llamadas++ == 0) listOf(original) else listOf(enTransito)
            }
            coEvery { cambiarEstado(any(), any()) } returns enTransito

            viewModel = crearViewModel()
            viewModel.inicializar()
            advanceUntilIdle()
            viewModel.abrirDetalle("car-001")

            assertTrue(EstadoCarga.IN_TRANSIT in viewModel.destinosDetalle())
            assertFalse(EstadoCarga.COMPLETED in viewModel.destinosDetalle())

            viewModel.solicitarCambioEstado(EstadoCarga.IN_TRANSIT)
            viewModel.confirmarCambioEstado()
            advanceUntilIdle()

            coVerify { cambiarEstado("car-001", EstadoCarga.IN_TRANSIT) }
            assertNull(viewModel.estado.value.confirmacion)
            assertEquals(
                EstadoCarga.IN_TRANSIT,
                viewModel.estado.value.detalle
                    ?.estado,
            )
        }

    private fun stubListados() {
        coEvery { listarCargas() } returns listOf(A1Fixtures.carga())
        coEvery { listarPedidos() } returns listOf(A1Fixtures.pedidoAprobado)
        coEvery { listarEstablecimientos() } returns listOf(A1Fixtures.tienda)
        coEvery { listarProductos() } returns listOf(A1Fixtures.leche)
        coEvery { listarVehiculos() } returns listOf(A1Fixtures.vehiculo)
        coEvery { listarConductores() } returns listOf(Fixtures.driver)
    }

    private companion object {
        const val DELTA = 0.001
        const val DELTA_F = 0.001f
    }
}
