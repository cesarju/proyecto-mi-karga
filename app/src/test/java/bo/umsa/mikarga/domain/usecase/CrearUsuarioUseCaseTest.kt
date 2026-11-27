package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.Fixtures
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.NuevoUsuario
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.repository.UserRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CrearUsuarioUseCaseTest {
    private val repositorio = mockk<UserRepository>()
    private val casoUso = CrearUsuarioUseCase(repositorio)

    private fun solicitud(
        nombre: String = "Nuevo Conductor",
        username: String = "nconductor",
        email: String = "nuevo@mikarga.bo",
        contrasena: String = "secreto123",
        rol: Rol = Rol.DRIVER,
        storeId: String? = null,
    ) = NuevoUsuario(nombre, username, email, contrasena, rol, storeId)

    @Test
    fun `crea un conductor normalizando los datos`() =
        runTest {
            val capturada = slot<NuevoUsuario>()
            coEvery { repositorio.crearUsuario(capture(capturada)) } returns Fixtures.driver

            casoUso(solicitud(nombre = "  Nuevo Conductor  ", username = "  NConductor  ", email = "  NUEVO@MIKARGA.BO "))

            val enviada = capturada.captured
            assertEquals("Nuevo Conductor", enviada.nombre)
            assertEquals("nconductor", enviada.username)
            assertEquals("nuevo@mikarga.bo", enviada.email)
            assertNull(enviada.storeId)
        }

    @Test
    fun `crea una tienda con su storeId`() =
        runTest {
            val capturada = slot<NuevoUsuario>()
            coEvery { repositorio.crearUsuario(capture(capturada)) } returns Fixtures.store

            casoUso(
                solicitud(
                    username = "tiendanueva",
                    email = "tienda@mikarga.bo",
                    rol = Rol.STORE,
                    storeId = Fixtures.TIENDA_ID,
                ),
            )

            assertEquals(Fixtures.TIENDA_ID, capturada.captured.storeId)
        }

    @Test
    fun `rechaza un nombre de usuario invalido`() =
        runTest {
            val error = runCatching { casoUso(solicitud(username = "ab")) }.exceptionOrNull()

            assertTrue(error is ErrorDominio)
            assertEquals(CodigoError.VALIDACION, (error as ErrorDominio).codigo)
            coVerify(exactly = 0) { repositorio.crearUsuario(any()) }
        }

    @Test
    fun `exige tienda para el rol store`() =
        runTest {
            val error =
                runCatching { casoUso(solicitud(rol = Rol.STORE, storeId = null)) }.exceptionOrNull()

            assertTrue(error is ErrorDominio)
            assertEquals(CodigoError.VALIDACION, (error as ErrorDominio).codigo)
        }

    @Test
    fun `rechaza una contrasena corta`() =
        runTest {
            val error = runCatching { casoUso(solicitud(contrasena = "1234567")) }.exceptionOrNull()

            assertTrue(error is ErrorDominio)
            assertEquals(CodigoError.VALIDACION, (error as ErrorDominio).codigo)
        }
}
