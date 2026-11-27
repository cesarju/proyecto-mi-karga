package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.Fixtures
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.repository.UserRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CambiarEstadoUsuarioUseCaseTest {
    private val repositorio = mockk<UserRepository>()
    private val casoUso = CambiarEstadoUsuarioUseCase(repositorio)

    @Test
    fun `rechaza un userId vacio`() =
        runTest {
            val error = runCatching { casoUso("  ", false) }.exceptionOrNull()

            assertTrue(error is ErrorDominio)
            assertEquals(CodigoError.VALIDACION, (error as ErrorDominio).codigo)
            coVerify(exactly = 0) { repositorio.cambiarEstado(any(), any()) }
        }

    @Test
    fun `delega la desactivacion al repositorio`() =
        runTest {
            coEvery { repositorio.cambiarEstado(Fixtures.driver.id, false) } returns
                Fixtures.driver.copy(activo = false)

            val resultado = casoUso(Fixtures.driver.id, false)

            assertEquals(false, resultado.activo)
            coVerify(exactly = 1) { repositorio.cambiarEstado(Fixtures.driver.id, false) }
        }
}
