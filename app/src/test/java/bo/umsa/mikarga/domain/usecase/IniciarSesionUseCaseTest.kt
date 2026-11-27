package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.Fixtures
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.repository.AuthRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class IniciarSesionUseCaseTest {
    private val repositorio = mockk<AuthRepository>()
    private val casoUso = IniciarSesionUseCase(repositorio)

    @Test
    fun `rechaza un identificador vacio`() =
        runTest {
            val error = runCatching { casoUso("   ", "secreto123") }.exceptionOrNull()

            assertTrue(error is ErrorDominio)
            assertEquals(CodigoError.VALIDACION, (error as ErrorDominio).codigo)
            coVerify(exactly = 0) { repositorio.iniciarSesion(any(), any()) }
        }

    @Test
    fun `rechaza un correo invalido`() =
        runTest {
            val error = runCatching { casoUso("correo-invalido@", "secreto123") }.exceptionOrNull()

            assertTrue(error is ErrorDominio)
            assertEquals(CodigoError.VALIDACION, (error as ErrorDominio).codigo)
        }

    @Test
    fun `rechaza una contrasena demasiado corta`() =
        runTest {
            val error = runCatching { casoUso("admin", "123") }.exceptionOrNull()

            assertTrue(error is ErrorDominio)
            assertEquals(CodigoError.VALIDACION, (error as ErrorDominio).codigo)
        }

    @Test
    fun `inicia sesion con nombre de usuario y recorta espacios`() =
        runTest {
            val sesion = Fixtures.sesion()
            coEvery { repositorio.iniciarSesion("admin", "secreto123") } returns sesion

            val resultado = casoUso("  admin  ", "secreto123")

            assertSame(sesion, resultado)
            coVerify(exactly = 1) { repositorio.iniciarSesion("admin", "secreto123") }
        }

    @Test
    fun `inicia sesion con correo`() =
        runTest {
            coEvery { repositorio.iniciarSesion("admin@mikarga.bo", "secreto123") } returns Fixtures.sesion()

            casoUso("admin@mikarga.bo", "secreto123")

            coVerify(exactly = 1) { repositorio.iniciarSesion("admin@mikarga.bo", "secreto123") }
        }

    @Test
    fun `propaga el error del repositorio`() =
        runTest {
            val error = ErrorDominio(CodigoError.CREDENCIALES, "Credenciales invalidas.")
            coEvery { repositorio.iniciarSesion(any(), any()) } throws error

            val resultado = runCatching { casoUso("admin", "secreto123") }.exceptionOrNull()

            assertSame(error, resultado)
        }
}
