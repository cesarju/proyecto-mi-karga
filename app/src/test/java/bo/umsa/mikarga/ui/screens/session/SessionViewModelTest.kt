package bo.umsa.mikarga.ui.screens.session

import bo.umsa.mikarga.Fixtures
import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.repository.AuthRepository
import bo.umsa.mikarga.domain.usecase.CerrarSesionUseCase
import bo.umsa.mikarga.domain.usecase.ObservarSesionUseCase
import bo.umsa.mikarga.domain.usecase.RestaurarSesionUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repositorio = mockk<AuthRepository>()
    private val flujo = MutableStateFlow<Sesion?>(null)

    @Before
    fun setUp() {
        every { repositorio.sesion } returns flujo
    }

    /** Se crea dentro de cada prueba para que vea los stubs ya configurados. */
    private fun crearViewModel(): SessionViewModel =
        SessionViewModel(
            RestaurarSesionUseCase(repositorio),
            ObservarSesionUseCase(repositorio),
            CerrarSesionUseCase(repositorio),
        )

    @Test
    fun `sin sesion guardada pasa a sin sesion`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { repositorio.restaurarSesion() } returns null

            val viewModel = crearViewModel()
            advanceUntilIdle()

            assertEquals(EstadoSesion.SinSesion, viewModel.estado.value)
        }

    @Test
    fun `con sesion guardada pasa a con sesion`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val sesion = Fixtures.sesion()
            coEvery { repositorio.restaurarSesion() } returns sesion
            flujo.value = sesion

            val viewModel = crearViewModel()
            advanceUntilIdle()

            assertEquals(EstadoSesion.ConSesion(sesion), viewModel.estado.value)
        }

    @Test
    fun `vuelve a sin sesion cuando el flujo se limpia`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val sesion = Fixtures.sesion()
            coEvery { repositorio.restaurarSesion() } returns sesion
            flujo.value = sesion

            val viewModel = crearViewModel()
            advanceUntilIdle()
            assertEquals(EstadoSesion.ConSesion(sesion), viewModel.estado.value)

            flujo.value = null
            advanceUntilIdle()

            assertEquals(EstadoSesion.SinSesion, viewModel.estado.value)
        }

    @Test
    fun `cerrar sesion delega en el repositorio`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { repositorio.restaurarSesion() } returns null
            coEvery { repositorio.cerrarSesion() } returns Unit

            val viewModel = crearViewModel()
            advanceUntilIdle()

            viewModel.cerrarSesion()
            advanceUntilIdle()

            coVerify(exactly = 1) { repositorio.cerrarSesion() }
        }
}
