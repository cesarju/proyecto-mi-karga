package bo.umsa.mikarga.ui.screens.login

import bo.umsa.mikarga.Fixtures
import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.repository.AuthRepository
import bo.umsa.mikarga.domain.usecase.IniciarSesionUseCase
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repositorio = mockk<AuthRepository>()
    private lateinit var viewModel: LoginViewModel

    @Before
    fun setUp() {
        viewModel = LoginViewModel(IniciarSesionUseCase(repositorio))
    }

    @Test
    fun `inicia sesion correctamente`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { repositorio.iniciarSesion("admin", "secreto123") } returns Fixtures.sesion()

            viewModel.cambiarIdentificador("admin")
            viewModel.cambiarContrasena("secreto123")
            viewModel.ingresar()
            advanceUntilIdle()

            val estado = viewModel.estado.value
            assertFalse(estado.cargando)
            assertNull(estado.error)
            coVerify(exactly = 1) { repositorio.iniciarSesion("admin", "secreto123") }
        }

    @Test
    fun `muestra el error de credenciales`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { repositorio.iniciarSesion(any(), any()) } throws
                ErrorDominio(CodigoError.CREDENCIALES, "Correo o contrasena incorrectos.")

            viewModel.cambiarIdentificador("admin")
            viewModel.cambiarContrasena("secreto123")
            viewModel.ingresar()
            advanceUntilIdle()

            val estado = viewModel.estado.value
            assertFalse(estado.cargando)
            assertEquals("Correo o contrasena incorrectos.", estado.error)
        }

    @Test
    fun `valida los campos antes de llamar al repositorio`() =
        runTest(mainDispatcherRule.testDispatcher) {
            viewModel.ingresar()
            advanceUntilIdle()

            val estado = viewModel.estado.value
            assertFalse(estado.cargando)
            assertTrue(estado.error != null)
            coVerify(exactly = 0) { repositorio.iniciarSesion(any(), any()) }
        }

    @Test
    fun `cambiar un campo limpia el error`() =
        runTest(mainDispatcherRule.testDispatcher) {
            viewModel.ingresar()
            advanceUntilIdle()
            assertTrue(viewModel.estado.value.error != null)

            viewModel.cambiarIdentificador("admin")

            assertNull(viewModel.estado.value.error)
        }

    @Test
    fun `alterna la visibilidad de la contrasena`() {
        assertFalse(viewModel.estado.value.contrasenaVisible)

        viewModel.alternarContrasenaVisible()
        assertTrue(viewModel.estado.value.contrasenaVisible)

        viewModel.alternarContrasenaVisible()
        assertFalse(viewModel.estado.value.contrasenaVisible)
    }
}
