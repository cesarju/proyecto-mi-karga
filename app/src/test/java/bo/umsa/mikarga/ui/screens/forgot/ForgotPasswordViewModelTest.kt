package bo.umsa.mikarga.ui.screens.forgot

import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.repository.AuthRepository
import bo.umsa.mikarga.domain.usecase.RecuperarContrasenaUseCase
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
class ForgotPasswordViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repositorio = mockk<AuthRepository>()
    private lateinit var viewModel: ForgotPasswordViewModel

    @Before
    fun setUp() {
        viewModel = ForgotPasswordViewModel(RecuperarContrasenaUseCase(repositorio))
    }

    @Test
    fun `envia el correo normalizado y muestra confirmacion`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { repositorio.enviarRecuperacion("admin@mikarga.bo") } returns Unit

            viewModel.cambiarEmail("  ADMIN@MIKARGA.BO ")
            viewModel.enviar()
            advanceUntilIdle()

            val estado = viewModel.estado.value
            assertFalse(estado.cargando)
            assertNull(estado.error)
            assertTrue(estado.mensaje != null)
            coVerify(exactly = 1) { repositorio.enviarRecuperacion("admin@mikarga.bo") }
        }

    @Test
    fun `rechaza un correo invalido sin llamar al repositorio`() =
        runTest(mainDispatcherRule.testDispatcher) {
            viewModel.cambiarEmail("correo-invalido")
            viewModel.enviar()
            advanceUntilIdle()

            assertTrue(viewModel.estado.value.error != null)
            coVerify(exactly = 0) { repositorio.enviarRecuperacion(any()) }
        }

    @Test
    fun `muestra el error de red`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { repositorio.enviarRecuperacion(any()) } throws
                ErrorDominio(CodigoError.RED, "Sin conexion. Revisa tu red e intenta nuevamente.")

            viewModel.cambiarEmail("admin@mikarga.bo")
            viewModel.enviar()
            advanceUntilIdle()

            val estado = viewModel.estado.value
            assertFalse(estado.cargando)
            assertEquals("Sin conexion. Revisa tu red e intenta nuevamente.", estado.error)
            assertNull(estado.mensaje)
        }
}
