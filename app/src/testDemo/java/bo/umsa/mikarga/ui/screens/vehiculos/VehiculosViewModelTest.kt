package bo.umsa.mikarga.ui.screens.vehiculos

import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.usecase.CambiarEstadoVehiculoUseCase
import bo.umsa.mikarga.domain.usecase.GuardarVehiculoUseCase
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

/** Pruebas de gestion de flota y cambios de estado. */
@OptIn(ExperimentalCoroutinesApi::class)
class VehiculosViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val listar = mockk<ListarVehiculosUseCase>()
    private val guardar = mockk<GuardarVehiculoUseCase>()
    private val cambiarEstado = mockk<CambiarEstadoVehiculoUseCase>()
    private lateinit var viewModel: VehiculosViewModel

    private fun crearViewModel() = VehiculosViewModel(listar, guardar, cambiarEstado)

    @Test
    fun `carga la flota al iniciar`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listar() } returns listOf(A1Fixtures.vehiculo)

            viewModel = crearViewModel()
            viewModel.cargar()
            advanceUntilIdle()

            assertEquals(1, viewModel.estado.value.vehiculos.size)
            assertFalse(viewModel.estado.value.cargando)
        }

    @Test
    fun `guarda un vehiculo nuevo`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listar() } returns listOf(A1Fixtures.vehiculo)
            coEvery { guardar(any()) } returns A1Fixtures.vehiculo

            viewModel = crearViewModel()
            viewModel.abrirCrear()
            viewModel.cambiarPlaca("1234-ABC")
            viewModel.cambiarModelo("Mitsubishi Canter")
            viewModel.cambiarCapacidad("100")
            viewModel.guardar()
            advanceUntilIdle()

            coVerify(exactly = 1) { guardar(any()) }
            assertNull(viewModel.estado.value.formulario)
            assertEquals("Vehiculo creado.", viewModel.estado.value.mensaje)
        }

    @Test
    fun `muestra el error de placa duplicada`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listar() } returns listOf(A1Fixtures.vehiculo)
            coEvery { guardar(any()) } throws
                ErrorDominio(CodigoError.VALIDACION, "La placa 1234-ABC ya esta registrada.")

            viewModel = crearViewModel()
            viewModel.abrirCrear()
            viewModel.guardar()
            advanceUntilIdle()

            assertTrue(
                viewModel.estado.value.errorFormulario
                    .orEmpty()
                    .contains("placa"),
            )
            assertFalse(viewModel.estado.value.guardando)
        }

    @Test
    fun `cambia el estado del vehiculo tras confirmacion`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listar() } returns listOf(A1Fixtures.vehiculo)
            coEvery { cambiarEstado(A1Fixtures.VEHICULO_ID, EstadoVehiculo.FUERA_DE_SERVICIO) } returns
                A1Fixtures.vehiculo.copy(estado = EstadoVehiculo.FUERA_DE_SERVICIO)

            viewModel = crearViewModel()
            viewModel.cargar()
            advanceUntilIdle()
            viewModel.solicitarCambioEstado(A1Fixtures.vehiculo, EstadoVehiculo.FUERA_DE_SERVICIO)
            viewModel.confirmarCambioEstado()
            advanceUntilIdle()

            assertEquals(
                EstadoVehiculo.FUERA_DE_SERVICIO,
                viewModel.estado.value.vehiculos[0]
                    .estado,
            )
            assertNull(viewModel.estado.value.confirmacion)
            assertEquals("Estado del vehiculo actualizado.", viewModel.estado.value.mensaje)
        }
}
