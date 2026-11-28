package bo.umsa.mikarga.ui.screens.establecimientos

import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.usecase.CambiarActivoEstablecimientoUseCase
import bo.umsa.mikarga.domain.usecase.GuardarEstablecimientoUseCase
import bo.umsa.mikarga.domain.usecase.ListarEstablecimientosUseCase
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

/** Pruebas del alta, edicion y activacion de establecimientos. */
@OptIn(ExperimentalCoroutinesApi::class)
class EstablecimientosViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val listar = mockk<ListarEstablecimientosUseCase>()
    private val guardar = mockk<GuardarEstablecimientoUseCase>()
    private val cambiarActivo = mockk<CambiarActivoEstablecimientoUseCase>()
    private lateinit var viewModel: EstablecimientosViewModel

    private fun crearViewModel() = EstablecimientosViewModel(listar, guardar, cambiarActivo)

    @Test
    fun `carga los establecimientos al iniciar`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listar() } returns listOf(A1Fixtures.tienda)

            viewModel = crearViewModel()
            viewModel.cargar()
            advanceUntilIdle()

            assertEquals(1, viewModel.estado.value.establecimientos.size)
            assertFalse(viewModel.estado.value.cargando)
        }

    @Test
    fun `refleja las coordenadas elegidas en el mapa`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listar() } returns emptyList()
            viewModel = crearViewModel()
            viewModel.abrirCrear()

            viewModel.elegirCoordenadas(-16.512345, -68.131234)

            assertEquals(
                "-16.512345",
                viewModel.estado.value.formulario
                    ?.latitud,
            )
            assertEquals(
                "-68.131234",
                viewModel.estado.value.formulario
                    ?.longitud,
            )
        }

    @Test
    fun `guarda un establecimiento nuevo`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listar() } returns listOf(A1Fixtures.tienda)
            coEvery { guardar(any()) } returns A1Fixtures.tienda

            viewModel = crearViewModel()
            viewModel.abrirCrear()
            viewModel.cambiarNombre("Tienda Sopocachi")
            viewModel.cambiarDireccion("Av. 20 de Octubre")
            viewModel.elegirCoordenadas(-16.5085, -68.129)
            viewModel.guardar()
            advanceUntilIdle()

            coVerify(exactly = 1) { guardar(any()) }
            assertNull(viewModel.estado.value.formulario)
            assertEquals("Establecimiento creado.", viewModel.estado.value.mensaje)
        }

    @Test
    fun `muestra el error de coordenadas invalidas`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listar() } returns emptyList()
            coEvery { guardar(any()) } throws
                ErrorDominio(CodigoError.VALIDACION, "La latitud debe estar entre -90 y 90.")

            viewModel = crearViewModel()
            viewModel.abrirCrear()
            viewModel.cambiarLatitud("120")
            viewModel.guardar()
            advanceUntilIdle()

            assertTrue(
                viewModel.estado.value.errorFormulario
                    .orEmpty()
                    .contains("latitud"),
            )
            assertFalse(viewModel.estado.value.guardando)
        }

    @Test
    fun `desactiva un establecimiento tras confirmacion`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listar() } returns listOf(A1Fixtures.tienda)
            coEvery { cambiarActivo(A1Fixtures.tienda.id, false) } returns
                A1Fixtures.tienda.copy(activo = false)

            viewModel = crearViewModel()
            viewModel.cargar()
            advanceUntilIdle()
            viewModel.solicitarCambioActivo(A1Fixtures.tienda, false)
            viewModel.confirmarCambioActivo()
            advanceUntilIdle()

            assertFalse(
                viewModel.estado.value.establecimientos[0]
                    .activo,
            )
            assertNull(viewModel.estado.value.confirmacion)
            assertEquals("Establecimiento desactivado.", viewModel.estado.value.mensaje)
        }
}
