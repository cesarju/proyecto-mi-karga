package bo.umsa.mikarga.ui.screens.home

import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.ResumenInicio
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.usecase.ObtenerResumenInicioUseCase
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

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val obtenerResumen = mockk<ObtenerResumenInicioUseCase>()
    private val usuario = Usuario("u1", "Ana", "ana", "ana@mikarga.bo", Rol.ADMIN)

    @Test
    fun `empieza cargando`() {
        assertTrue(HomeViewModel(obtenerResumen).estado.value.cargando)
    }

    @Test
    fun `carga el resumen y deja de cargar`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val resumen = ResumenInicio.Operacion(1, 2, 3)
            coEvery { obtenerResumen(usuario) } returns resumen
            val viewModel = HomeViewModel(obtenerResumen)

            viewModel.cargar(usuario)
            advanceUntilIdle()

            val estado = viewModel.estado.value
            assertFalse(estado.cargando)
            assertNull(estado.error)
            assertEquals(resumen, estado.resumen)
        }

    @Test
    fun `un error de dominio muestra el detalle y permite reintentar`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { obtenerResumen(usuario) } throws ErrorDominio(CodigoError.VALIDACION, "Sin conexion")
            val viewModel = HomeViewModel(obtenerResumen)

            viewModel.cargar(usuario)
            advanceUntilIdle()

            assertEquals("Sin conexion", viewModel.estado.value.error)
            assertFalse(viewModel.estado.value.cargando)

            coEvery { obtenerResumen(usuario) } returns ResumenInicio.Operacion(0, 0, 0)
            viewModel.cargar(usuario)
            advanceUntilIdle()

            assertNull(viewModel.estado.value.error)
            assertEquals(ResumenInicio.Operacion(0, 0, 0), viewModel.estado.value.resumen)
        }
}
