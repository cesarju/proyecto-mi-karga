package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.repository.EstablecimientoRepository
import bo.umsa.mikarga.domain.repository.ProductoRepository
import bo.umsa.mikarga.domain.repository.VehiculoRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Validaciones del catalogo, establecimientos y flota. */
@OptIn(ExperimentalCoroutinesApi::class)
class CatalogoUseCasesTest {
    private val productos = mockk<ProductoRepository>()
    private val establecimientos = mockk<EstablecimientoRepository>()
    private val vehiculos = mockk<VehiculoRepository>()

    @Test
    fun `guarda producto nuevo con datos normalizados`() =
        runTest {
            coEvery { productos.crear(any()) } answers { firstArg() }

            val guardado =
                GuardarProductoUseCase(productos)(
                    A1Fixtures.leche.copy(id = "", nombre = "  Leche Entera  ", unidad = "  litro  "),
                )

            assertEquals("Leche Entera", guardado.nombre)
            assertEquals("litro", guardado.unidad)
            assertTrue(guardado.id.startsWith("prod-"))
        }

    @Test
    fun `rechaza producto con peso o precio invalido`() =
        runTest {
            val caso = GuardarProductoUseCase(productos)
            val sinPeso = errorDe { caso(A1Fixtures.leche.copy(pesoKg = 0.0)) }
            val precioNegativo = errorDe { caso(A1Fixtures.leche.copy(precioBs = -1.0)) }
            val sinNombre = errorDe { caso(A1Fixtures.leche.copy(nombre = "   ")) }

            assertEquals(CodigoError.VALIDACION, sinPeso.codigo)
            assertEquals(CodigoError.VALIDACION, precioNegativo.codigo)
            assertEquals(CodigoError.VALIDACION, sinNombre.codigo)
            coVerify(exactly = 0) { productos.crear(any()) }
        }

    @Test
    fun `rechaza establecimiento con coordenadas fuera de rango`() =
        runTest {
            val caso = GuardarEstablecimientoUseCase(establecimientos)
            val latitud = errorDe { caso(A1Fixtures.tienda.copy(latitud = 91.0)) }
            val longitud = errorDe { caso(A1Fixtures.tienda.copy(longitud = -181.0)) }

            assertTrue(latitud.message.orEmpty().contains("latitud"))
            assertTrue(longitud.message.orEmpty().contains("longitud"))
            coVerify(exactly = 0) { establecimientos.crear(any()) }
        }

    @Test
    fun `guarda vehiculo con placa unica en mayusculas`() =
        runTest {
            coEvery { vehiculos.listar() } returns
                listOf(A1Fixtures.vehiculo.copy(id = "otro", placa = "9999-ZZZ"))
            coEvery { vehiculos.crear(any()) } answers { firstArg() }

            val guardado =
                GuardarVehiculoUseCase(vehiculos)(
                    A1Fixtures.vehiculo.copy(id = "", placa = "1234-abc"),
                )

            assertEquals("1234-ABC", guardado.placa)
            assertTrue(guardado.id.startsWith("veh-"))
        }

    @Test
    fun `rechaza placa duplicada y capacidad invalida`() =
        runTest {
            coEvery { vehiculos.listar() } returns listOf(A1Fixtures.vehiculo)
            val caso = GuardarVehiculoUseCase(vehiculos)

            val duplicada =
                errorDe {
                    caso(A1Fixtures.vehiculo.copy(id = "", placa = "1234-abc"))
                }
            val sinCapacidad =
                errorDe {
                    caso(A1Fixtures.vehiculo.copy(capacidadKg = 0.0))
                }

            assertTrue(duplicada.message.orEmpty().contains("ya esta registrada"))
            assertEquals(CodigoError.VALIDACION, sinCapacidad.codigo)
            coVerify(exactly = 0) { vehiculos.crear(any()) }
        }

    @Test
    fun `cambia el estado operativo del vehiculo`() =
        runTest {
            coEvery { vehiculos.cambiarEstado(any(), any()) } answers {
                A1Fixtures.vehiculo.copy(estado = secondArg())
            }
            coEvery { vehiculos.listar() } returns emptyList()

            val actualizado =
                CambiarEstadoVehiculoUseCase(vehiculos)(
                    A1Fixtures.VEHICULO_ID,
                    EstadoVehiculo.FUERA_DE_SERVICIO,
                )

            assertEquals(EstadoVehiculo.FUERA_DE_SERVICIO, actualizado.estado)
        }

    private suspend fun errorDe(accion: suspend () -> Unit): ErrorDominio {
        try {
            accion()
        } catch (error: ErrorDominio) {
            return error
        }
        throw AssertionError("Se esperaba un ErrorDominio")
    }
}
