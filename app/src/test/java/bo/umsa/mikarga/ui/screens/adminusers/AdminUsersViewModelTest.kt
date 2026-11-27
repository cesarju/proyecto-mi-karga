package bo.umsa.mikarga.ui.screens.adminusers

import bo.umsa.mikarga.Fixtures
import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.NuevoUsuario
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.repository.UserRepository
import bo.umsa.mikarga.domain.usecase.ActualizarUsuarioUseCase
import bo.umsa.mikarga.domain.usecase.CambiarEstadoUsuarioUseCase
import bo.umsa.mikarga.domain.usecase.CrearUsuarioUseCase
import bo.umsa.mikarga.domain.usecase.ListarTiendasUseCase
import bo.umsa.mikarga.domain.usecase.ListarUsuariosUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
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
class AdminUsersViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repositorio = mockk<UserRepository>()

    @Before
    fun setUp() {
        coEvery { repositorio.listarUsuarios() } returns listOf(Fixtures.admin, Fixtures.driver)
        coEvery { repositorio.listarTiendas() } returns listOf(Fixtures.tienda)
    }

    /** Se crea dentro de cada prueba para que vea los stubs ya configurados. */
    private fun crearViewModel(): AdminUsersViewModel =
        AdminUsersViewModel(
            ListarUsuariosUseCase(repositorio),
            ListarTiendasUseCase(repositorio),
            CrearUsuarioUseCase(repositorio),
            ActualizarUsuarioUseCase(repositorio),
            CambiarEstadoUsuarioUseCase(repositorio),
        )

    @Test
    fun `carga usuarios y tiendas al iniciar`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = crearViewModel()
            advanceUntilIdle()

            val estado = viewModel.estado.value
            assertEquals(2, estado.usuarios.size)
            assertEquals(1, estado.tiendas.size)
            assertFalse(estado.cargando)
            assertNull(estado.error)
        }

    @Test
    fun `muestra el error de carga`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { repositorio.listarUsuarios() } throws
                ErrorDominio(CodigoError.SERVIDOR, "No se pudieron cargar los usuarios.")

            val viewModel = crearViewModel()
            advanceUntilIdle()

            val estado = viewModel.estado.value
            assertFalse(estado.cargando)
            assertEquals("No se pudieron cargar los usuarios.", estado.error)
        }

    @Test
    fun `abrir crear inicializa un formulario vacio`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = crearViewModel()
            advanceUntilIdle()

            viewModel.abrirCrear()

            val formulario = viewModel.estado.value.formulario
            assertTrue(formulario != null)
            assertEquals(false, formulario?.esEdicion)
            assertEquals(Rol.DRIVER, formulario?.rol)
        }

    @Test
    fun `abrir editar copia los datos del usuario`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = crearViewModel()
            advanceUntilIdle()

            viewModel.abrirEditar(Fixtures.driver)

            val formulario = viewModel.estado.value.formulario
            assertEquals(true, formulario?.esEdicion)
            assertEquals(Fixtures.driver.id, formulario?.userId)
            assertEquals(Fixtures.driver.username, formulario?.username)
            assertEquals(Fixtures.driver.email, formulario?.email)
        }

    @Test
    fun `guarda un usuario nuevo`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = crearViewModel()
            advanceUntilIdle()
            val capturada = slot<NuevoUsuario>()
            coEvery { repositorio.crearUsuario(capture(capturada)) } returns
                Fixtures.driver.copy(id = "uid_nuevo", username = "nuevo")

            viewModel.abrirCrear()
            viewModel.cambiarNombre("Nuevo Conductor")
            viewModel.cambiarUsername("nuevo")
            viewModel.cambiarEmail("nuevo@mikarga.bo")
            viewModel.cambiarContrasena("secreto123")
            viewModel.guardar()
            advanceUntilIdle()

            assertEquals("nuevo", capturada.captured.username)
            assertEquals("secreto123", capturada.captured.contrasena)
            assertNull(viewModel.estado.value.formulario)
            assertEquals("Usuario creado.", viewModel.estado.value.mensaje)
        }

    @Test
    fun `mantiene el formulario si la creacion falla`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = crearViewModel()
            advanceUntilIdle()
            coEvery { repositorio.crearUsuario(any()) } throws
                ErrorDominio(CodigoError.VALIDACION, "El correo ya existe.")

            viewModel.abrirCrear()
            viewModel.cambiarNombre("Nuevo")
            viewModel.cambiarUsername("nuevo")
            viewModel.cambiarEmail("nuevo@mikarga.bo")
            viewModel.cambiarContrasena("secreto123")
            viewModel.guardar()
            advanceUntilIdle()

            val estado = viewModel.estado.value
            assertTrue(estado.formulario != null)
            assertEquals("El correo ya existe.", estado.errorFormulario)
            assertFalse(estado.guardando)
        }

    @Test
    fun `al cambiar de rol store a otro se limpia la tienda`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = crearViewModel()
            advanceUntilIdle()

            viewModel.abrirCrear()
            viewModel.cambiarTienda(Fixtures.TIENDA_ID)
            viewModel.cambiarRol(Rol.STORE)
            assertEquals(
                Fixtures.TIENDA_ID,
                viewModel.estado.value.formulario
                    ?.storeId,
            )

            viewModel.cambiarRol(Rol.DRIVER)
            assertNull(
                viewModel.estado.value.formulario
                    ?.storeId,
            )
        }

    @Test
    fun `actualiza el estado del usuario en la lista`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = crearViewModel()
            advanceUntilIdle()
            coEvery { repositorio.cambiarEstado(Fixtures.driver.id, false) } returns
                Fixtures.driver.copy(activo = false)

            viewModel.alternarActivo(Fixtures.driver, false)
            advanceUntilIdle()

            val actualizado =
                viewModel.estado.value.usuarios
                    .first { it.id == Fixtures.driver.id }
            assertFalse(actualizado.activo)
            assertEquals("Estado actualizado.", viewModel.estado.value.mensaje)
            coVerify(exactly = 1) { repositorio.cambiarEstado(Fixtures.driver.id, false) }
        }

    @Test
    fun `consumir mensaje lo limpia`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = crearViewModel()
            advanceUntilIdle()
            coEvery { repositorio.cambiarEstado(Fixtures.driver.id, false) } returns
                Fixtures.driver.copy(activo = false)

            viewModel.alternarActivo(Fixtures.driver, false)
            advanceUntilIdle()

            viewModel.consumirMensaje()

            assertNull(viewModel.estado.value.mensaje)
        }
}
