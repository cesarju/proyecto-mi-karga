package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.A3Fixtures
import bo.umsa.mikarga.Fixtures
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.repository.CargaRepository
import bo.umsa.mikarga.domain.repository.PedidoRepository
import bo.umsa.mikarga.domain.repository.ProductoRepository
import bo.umsa.mikarga.domain.repository.UserRepository
import bo.umsa.mikarga.domain.repository.VehiculoRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pruebas de creacion, transiciones y consulta de cargas. */
@OptIn(ExperimentalCoroutinesApi::class)
class CargaUseCasesTest {
    private val cargas = mockk<CargaRepository>()
    private val pedidos = mockk<PedidoRepository>()
    private val productos = mockk<ProductoRepository>()
    private val vehiculos = mockk<VehiculoRepository>()
    private val usuarios = mockk<UserRepository>()
    private val notificador = A3Fixtures.NotificadorFalso()

    private fun crearCarga() =
        CrearCargaUseCase(
            cargas = cargas,
            pedidos = pedidos,
            productos = productos,
            vehiculos = vehiculos,
            usuarios = usuarios,
            notificarAsignacion =
                NotificarAsignacionCargaUseCase(
                    notificador = notificador,
                    reloj =
                        bo.umsa.mikarga.domain.service
                            .RelojSistema(),
                ),
        )

    @Test
    fun `crea carga aprobada y la deja asignada`() =
        runTest {
            prepararDependencias()
            val captura = slot<Carga>()
            coEvery { cargas.crear(capture(captura)) } answers { captura.captured }

            val carga =
                crearCarga()(
                    pedidoIds = listOf(A1Fixtures.PEDIDO_ID),
                    vehiculoId = A1Fixtures.VEHICULO_ID,
                    conductorId = A1Fixtures.CONDUCTOR_ID,
                )

            assertEquals(EstadoCarga.ASSIGNED, carga.estado)
            assertEquals(3, carga.historial.size)
            assertEquals(EstadoCarga.PREPARED, carga.historial[1].estado)
            assertEquals(EstadoCarga.ASSIGNED, carga.historial[2].estado)
            assertEquals(listOf(A1Fixtures.PEDIDO_ID), carga.pedidoIds)
            coVerify { vehiculos.actualizar(match { it.estado == EstadoVehiculo.ASIGNADO }) }
        }

    @Test
    fun `rechaza carga con pedidos no aprobados`() =
        runTest {
            coEvery { pedidos.listar() } returns listOf(A1Fixtures.pedidoSolicitud)

            val error =
                ejecutarConError {
                    crearCarga()(
                        listOf(A1Fixtures.pedidoSolicitud.id),
                        A1Fixtures.VEHICULO_ID,
                        A1Fixtures.CONDUCTOR_ID,
                    )
                }

            assertEquals(CodigoError.VALIDACION, error.codigo)
            coVerify(exactly = 0) { cargas.crear(any()) }
        }

    @Test
    fun `rechaza carga que supera la capacidad del vehiculo`() =
        runTest {
            coEvery { pedidos.listar() } returns listOf(A1Fixtures.pedidoAprobado)
            coEvery { productos.listar() } returns listOf(A1Fixtures.leche)
            coEvery { vehiculos.listar() } returns listOf(A1Fixtures.vehiculo.copy(capacidadKg = 1.0))
            coEvery { usuarios.listarUsuarios() } returns listOf(Fixtures.driver)
            coEvery { cargas.listar() } returns emptyList()

            val error =
                ejecutarConError {
                    crearCarga()(
                        listOf(A1Fixtures.PEDIDO_ID),
                        A1Fixtures.VEHICULO_ID,
                        A1Fixtures.CONDUCTOR_ID,
                    )
                }

            assertEquals(CodigoError.VALIDACION, error.codigo)
            coVerify(exactly = 0) { cargas.crear(any()) }
        }

    @Test
    fun `rechaza doble asignacion de vehiculo o conductor`() =
        runTest {
            prepararDependencias()
            coEvery { cargas.listar() } returns listOf(A1Fixtures.carga(id = "car-activa"))

            val error =
                ejecutarConError {
                    crearCarga()(
                        listOf(A1Fixtures.PEDIDO_ID),
                        A1Fixtures.VEHICULO_ID,
                        A1Fixtures.CONDUCTOR_ID,
                    )
                }

            assertEquals(CodigoError.VALIDACION, error.codigo)
        }

    @Test
    fun `cambia estado y libera el vehiculo al completar`() =
        runTest {
            coEvery { cargas.obtener("car-1") } returns
                A1Fixtures.carga(id = "car-1", estado = EstadoCarga.IN_TRANSIT)
            coEvery { cargas.actualizar(any()) } answers { firstArg() }
            coEvery { vehiculos.listar() } returns listOf(A1Fixtures.vehiculo)
            coEvery { vehiculos.actualizar(any()) } answers { firstArg() }

            val actualizada =
                CambiarEstadoCargaUseCase(cargas, vehiculos)("car-1", EstadoCarga.COMPLETED)

            assertEquals(EstadoCarga.COMPLETED, actualizada.estado)
            coVerify { vehiculos.actualizar(match { it.estado == EstadoVehiculo.DISPONIBLE }) }
        }

    @Test
    fun `rechaza transicion invalida`() =
        runTest {
            coEvery { cargas.obtener("car-1") } returns
                A1Fixtures.carga(id = "car-1", estado = EstadoCarga.COMPLETED)

            val error =
                ejecutarConError {
                    CambiarEstadoCargaUseCase(cargas, vehiculos)("car-1", EstadoCarga.IN_TRANSIT)
                }

            assertEquals(CodigoError.VALIDACION, error.codigo)
        }

    @Test
    fun `el conductor solo ve su carga activa`() =
        runTest {
            coEvery { cargas.listar() } returns
                listOf(
                    A1Fixtures.carga(id = "car-activa", estado = EstadoCarga.ASSIGNED),
                    A1Fixtures.carga(id = "car-cerrada", estado = EstadoCarga.COMPLETED),
                    A1Fixtures.carga(id = "car-otro", conductorId = "otro"),
                )

            val carga = MiCargaUseCase(cargas)(A1Fixtures.CONDUCTOR_ID)

            assertEquals("car-activa", carga?.id)
        }

    private suspend fun prepararDependencias() {
        coEvery { pedidos.listar() } returns listOf(A1Fixtures.pedidoAprobado)
        coEvery { productos.listar() } returns listOf(A1Fixtures.leche)
        coEvery { vehiculos.listar() } returns listOf(A1Fixtures.vehiculo)
        coEvery { vehiculos.actualizar(any()) } answers { firstArg() }
        coEvery { usuarios.listarUsuarios() } returns listOf(Fixtures.driver)
        coEvery { cargas.listar() } returns emptyList()
    }

    private suspend fun ejecutarConError(accion: suspend () -> Unit): ErrorDominio {
        try {
            accion()
        } catch (error: ErrorDominio) {
            return error
        }
        throw AssertionError("Se esperaba un ErrorDominio")
    }
}
