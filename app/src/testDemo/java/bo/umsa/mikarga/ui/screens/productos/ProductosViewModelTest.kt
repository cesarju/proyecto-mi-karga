package bo.umsa.mikarga.ui.screens.productos

import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.CategoriaProducto
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.usecase.CambiarActivoProductoUseCase
import bo.umsa.mikarga.domain.usecase.GuardarProductoUseCase
import bo.umsa.mikarga.domain.usecase.ListarProductosUseCase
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

/** Pruebas del estado de catalogo y sus operaciones. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProductosViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val listar = mockk<ListarProductosUseCase>()
    private val guardar = mockk<GuardarProductoUseCase>()
    private val cambiarActivo = mockk<CambiarActivoProductoUseCase>()
    private lateinit var viewModel: ProductosViewModel

    private fun crearViewModel() = ProductosViewModel(listar, guardar, cambiarActivo)

    @Test
    fun `carga el catalogo al iniciar`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listar() } returns listOf(A1Fixtures.leche)

            viewModel = crearViewModel()
            viewModel.cargar()
            advanceUntilIdle()

            assertEquals(1, viewModel.estado.value.productos.size)
            assertFalse(viewModel.estado.value.cargando)
        }

    @Test
    fun `busca y filtra por categoria`() {
        viewModel = crearViewModel()
        viewModel.cambiarBusqueda("leche")
        viewModel.cambiarFiltroCategoria(CategoriaProducto.LECHE)

        assertEquals("leche", viewModel.estado.value.busqueda)
        assertEquals(CategoriaProducto.LECHE, viewModel.estado.value.categoria)
    }

    @Test
    fun `guarda un producto y refresca la lista`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listar() } returns listOf(A1Fixtures.leche)
            coEvery { guardar(any()) } returns A1Fixtures.leche

            viewModel = crearViewModel()
            viewModel.abrirCrear()
            viewModel.cambiarNombre("Leche Entera 1 L")
            viewModel.cambiarPeso("1.0")
            viewModel.cambiarPrecio("8.5")
            viewModel.guardar()
            advanceUntilIdle()

            assertNull(viewModel.estado.value.formulario)
            assertEquals("Producto creado.", viewModel.estado.value.mensaje)
            coVerify(exactly = 1) { guardar(any()) }
        }

    @Test
    fun `muestra el error de validacion en el formulario`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listar() } returns emptyList()
            coEvery { guardar(any()) } throws
                ErrorDominio(CodigoError.VALIDACION, "El peso por unidad debe ser mayor a cero.")

            viewModel = crearViewModel()
            viewModel.abrirCrear()
            viewModel.guardar()
            advanceUntilIdle()

            assertTrue(
                viewModel.estado.value.errorFormulario
                    .orEmpty()
                    .contains("peso"),
            )
            assertFalse(viewModel.estado.value.guardando)
        }

    @Test
    fun `deshabilita un producto tras confirmacion`() =
        runTest(mainDispatcherRule.testDispatcher) {
            coEvery { listar() } returns listOf(A1Fixtures.leche)
            coEvery { cambiarActivo(A1Fixtures.PRODUCTO_ID, false) } returns
                A1Fixtures.leche.copy(activo = false)

            viewModel = crearViewModel()
            viewModel.cargar()
            advanceUntilIdle()
            viewModel.solicitarCambioActivo(A1Fixtures.leche, false)
            assertTrue(viewModel.estado.value.confirmacion != null)

            viewModel.confirmarCambioActivo()
            advanceUntilIdle()

            assertFalse(
                viewModel.estado.value.productos[0]
                    .activo,
            )
            assertNull(viewModel.estado.value.confirmacion)
            assertEquals("Producto deshabilitado.", viewModel.estado.value.mensaje)
        }
}
