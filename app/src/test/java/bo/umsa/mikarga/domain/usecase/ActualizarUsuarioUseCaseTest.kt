package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.Fixtures
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.EditarUsuario
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.repository.UserRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActualizarUsuarioUseCaseTest {
    private val repositorio = mockk<UserRepository>()
    private val casoUso = ActualizarUsuarioUseCase(repositorio)

    private fun solicitud(
        userId: String = Fixtures.driver.id,
        nombre: String = "Juan Quispe",
        username: String = "jquispe",
        email: String = "juan.quispe@mikarga.bo",
        rol: Rol = Rol.DRIVER,
        storeId: String? = null,
    ) = EditarUsuario(userId, nombre, username, email, rol, storeId)

    @Test
    fun `actualiza un usuario normalizando los datos`() =
        runTest {
            val capturada = slot<EditarUsuario>()
            coEvery { repositorio.actualizarUsuario(capture(capturada)) } returns Fixtures.driver

            casoUso(solicitud(nombre = "  Juan Quispe  ", email = "  JUAN.QUISPE@MIKARGA.BO "))

            val enviada = capturada.captured
            assertEquals("Juan Quispe", enviada.nombre)
            assertEquals("juan.quispe@mikarga.bo", enviada.email)
            assertEquals(Fixtures.driver.id, enviada.userId)
        }

    @Test
    fun `rechaza un userId vacio`() =
        runTest {
            val error = runCatching { casoUso(solicitud(userId = "   ")) }.exceptionOrNull()

            assertTrue(error is ErrorDominio)
            assertEquals(CodigoError.VALIDACION, (error as ErrorDominio).codigo)
            coVerify(exactly = 0) { repositorio.actualizarUsuario(any()) }
        }

    @Test
    fun `exige tienda al cambiar a rol store`() =
        runTest {
            val error =
                runCatching { casoUso(solicitud(rol = Rol.STORE, storeId = null)) }.exceptionOrNull()

            assertTrue(error is ErrorDominio)
            assertEquals(CodigoError.VALIDACION, (error as ErrorDominio).codigo)
        }

    @Test
    fun `conserva la tienda al actualizar un usuario store`() =
        runTest {
            val capturada = slot<EditarUsuario>()
            coEvery { repositorio.actualizarUsuario(capture(capturada)) } returns Fixtures.store

            casoUso(solicitud(rol = Rol.STORE, storeId = Fixtures.TIENDA_ID))

            assertEquals(Fixtures.TIENDA_ID, capturada.captured.storeId)
        }
}
