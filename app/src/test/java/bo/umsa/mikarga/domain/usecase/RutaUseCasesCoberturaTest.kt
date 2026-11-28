package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.A1Fixtures
import bo.umsa.mikarga.A2Fixtures
import bo.umsa.mikarga.A3Fixtures
import bo.umsa.mikarga.data.fake.FakeCargaRepository
import bo.umsa.mikarga.data.fake.FakeEstablecimientoRepository
import bo.umsa.mikarga.data.fake.FakePedidoRepository
import bo.umsa.mikarga.data.fake.FakeRutaRepository
import bo.umsa.mikarga.data.fake.FakeSimulacionRepository
import bo.umsa.mikarga.data.fake.FakeVehiculoRepository
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoDeteccion
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.MotivoCambio
import bo.umsa.mikarga.domain.model.PenalizacionTrafico
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SolicitudParada
import bo.umsa.mikarga.domain.model.Tramo
import bo.umsa.mikarga.domain.repository.PosicionRepository
import bo.umsa.mikarga.domain.service.RemoteRoutingService
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cubre las ramas de calculo, inicio, marcado y recalculo de rutas. */
@OptIn(ExperimentalCoroutinesApi::class)
class RutaUseCasesCoberturaTest {
    private val cargas = FakeCargaRepository()
    private val pedidos = FakePedidoRepository()
    private val establecimientos = FakeEstablecimientoRepository()
    private val vehiculos = FakeVehiculoRepository()
    private val rutas = FakeRutaRepository(A2Fixtures.motor)
    private val simulacion = FakeSimulacionRepository()
    private val reloj = A2Fixtures.RelojFijo()
    private val notificador = A3Fixtures.NotificadorFalso()

    private fun calcular(remoto: RemoteRoutingService = RemotoFalso()) =
        CalcularRutaUseCase(
            cargas = cargas,
            pedidos = pedidos,
            establecimientos = establecimientos,
            routing = A2Fixtures.motor,
            remoto = remoto,
            rutas = rutas,
        )

    private suspend fun cargaAsignada() =
        cargas.crear(
            A1Fixtures.carga(
                id = "car-cobertura",
                vehiculoId = vehiculos.listar().first().id,
                conductorId = A1Fixtures.CONDUCTOR_ID,
                pedidoIds = listOf("ped-demo-001"),
            ),
        )

    @Test
    fun `calcular usa el motor remoto y guarda la ruta con la carga`() =
        runTest {
            val carga = cargaAsignada()
            val remoto = RemotoFalso(A2Fixtures.ruta(cargaId = "remota"))

            val ruta = calcular(remoto)(carga.id, velocidadKmH = 35.0)

            assertEquals("rut-remota", ruta.id)
            assertEquals(carga.id, ruta.cargaId)
            assertEquals(carga.conductorId, ruta.conductorId)
            assertEquals(carga.id, rutas.obtener(carga.id)?.cargaId)
            assertEquals(1, remoto.optimizaciones)
        }

    @Test
    fun `calcular cae al motor local cuando el remoto no responde`() =
        runTest {
            val carga = cargaAsignada()

            val ruta = calcular(RemotoFalso(null))(carga.id)

            assertTrue(ruta.paradas.isNotEmpty())
            assertEquals(carga.id, ruta.cargaId)
        }

    @Test
    fun `calcular rechaza una carga inexistente`() =
        runTest {
            val error =
                runCatching { calcular()("car-inexistente") }.exceptionOrNull()
            check(error is ErrorDominio)
            assertEquals(CodigoError.NO_ENCONTRADO, error.codigo)
        }

    @Test
    fun `calcular rechaza una carga sin establecimientos`() =
        runTest {
            val carga = cargas.crear(A1Fixtures.carga(id = "car-vacia", pedidoIds = emptyList()))

            val error = runCatching { calcular()(carga.id) }.exceptionOrNull()
            check(error is ErrorDominio)
            assertEquals(CodigoError.VALIDACION, error.codigo)
        }

    @Test
    fun `iniciar recorrido valida asignacion y estado`() =
        runTest {
            val carga = cargaAsignada()
            val caso =
                IniciarRecorridoUseCase(
                    cargas = cargas,
                    calcularRuta = calcular(),
                    cambiarEstado = CambiarEstadoCargaUseCase(cargas, vehiculos),
                )

            val sinPermiso = runCatching { caso(carga.id, "otro-conductor") }.exceptionOrNull()
            check(sinPermiso is ErrorDominio)
            assertEquals(CodigoError.SIN_PERMISO, sinPermiso.codigo)

            val ruta = caso(carga.id, A1Fixtures.CONDUCTOR_ID)
            assertNotNull(ruta)
            assertEquals(EstadoCarga.IN_TRANSIT, cargas.obtener(carga.id)?.estado)

            val duplicado = runCatching { caso(carga.id, A1Fixtures.CONDUCTOR_ID) }.exceptionOrNull()
            check(duplicado is ErrorDominio)
            assertEquals(CodigoError.VALIDACION, duplicado.codigo)
        }

    @Test
    fun `marcar parada entregada conserva el orden de las demas`() =
        runTest {
            val ruta = rutas.guardar(A2Fixtures.ruta(estadoPrimera = EstadoParada.PENDIENTE))
            val objetivos = ruta.paradas.map { it.id }

            val actualizada = MarcarParadaEntregadaUseCase(rutas)(ruta.id, ruta.paradas.first().id)

            assertEquals(objetivos, actualizada.paradas.map { it.id })
            assertEquals(EstadoParada.ENTREGADA, actualizada.paradas.first().estado)
            assertEquals(EstadoParada.PENDIENTE, actualizada.paradas[1].estado)
            val error =
                runCatching { MarcarParadaEntregadaUseCase(rutas)("ruta-no", "p") }.exceptionOrNull()
            check(error is ErrorDominio)
            assertEquals(CodigoError.NO_ENCONTRADO, error.codigo)
        }

    @Test
    fun `simular trafico penaliza el tramo y persiste el recalculo`() =
        runTest {
            val ruta = rutas.guardar(A2Fixtures.ruta())
            val caso =
                SimularTraficoUseCase(
                    rutas = rutas,
                    recalcular =
                        RecalcularRutaUseCase(
                            routing = A2Fixtures.motor,
                            remoto = RemotoFalso(),
                            reloj = reloj,
                            notificador = notificador,
                        ),
                )

            val sinPendientes =
                runCatching { caso(ruta.copy(paradas = emptyList()), ruta.planta) }.exceptionOrNull()
            check(sinPendientes is ErrorDominio)
            assertEquals(CodigoError.VALIDACION, sinPendientes.codigo)
            val resultado = caso(ruta, Coordenada(-16.5, -68.12))
            assertEquals(MotivoCambio.TRAFICO, resultado.motivo)
            assertEquals(ruta.version + 1, rutas.obtenerPorId(ruta.id)?.version)
        }

    @Test
    fun `alternativa, activas y conexion usan sus repositorios`() =
        runTest {
            val ruta = rutas.guardar(A2Fixtures.ruta())
            val alternativa = ruta.copy(id = "ruta-alternativa")
            assertEquals(alternativa.id, ElegirRutaAlternativaUseCase(rutas)(alternativa).id)
            assertTrue(ListarRutasActivasUseCase(rutas)().any { it.id == alternativa.id })

            CambiarConexionUseCase(simulacion)(false)
            assertEquals(false, simulacion.conectado.first())
            CambiarConexionUseCase(simulacion)(true)
            assertEquals(true, simulacion.conectado.first())
        }

    @Test
    fun `registrar posicion sin cambio relevante no recalcula`() =
        runTest {
            val ruta = A2Fixtures.ruta()
            val posiciones = mockk<PosicionRepository>(relaxed = true)
            val recalcular = mockk<RecalcularRutaUseCase>(relaxed = true)
            val caso =
                RegistrarPosicionUseCase(
                    posiciones = posiciones,
                    rutas = rutas,
                    recalcular = recalcular,
                    reloj = reloj,
                )

            val resultado = caso(ruta, ruta.planta, EstadoDeteccion())

            assertEquals(null, resultado.recalculo)
            coVerify(exactly = 1) { posiciones.guardar(any()) }
        }

    @Test
    fun `recalcular etiqueta todos los motivos y calcula alternativa`() =
        runTest {
            val ruta = A2Fixtures.ruta()
            val remoto = RemotoFalso()
            val caso =
                RecalcularRutaUseCase(
                    routing = A2Fixtures.motor,
                    remoto = remoto,
                    reloj = reloj,
                    notificador = notificador,
                )
            val penalizacion =
                PenalizacionTrafico(
                    tramo = Tramo(ruta.planta, ruta.siguiente?.coordenada ?: ruta.planta),
                    minutosExtra = 10,
                )

            MotivoCambio.entries.forEach { motivo ->
                val resultado = caso(ruta, ruta.planta, motivo, penalizacion)
                assertEquals(motivo, resultado.motivo)
                assertTrue(resultado.cumpleObjetivo)
                assertTrue(notificador.enviados.isNotEmpty())
            }
            // Con penalizacion se calcula tambien la alternativa (2 llamadas por motivo).
            assertEquals(MotivoCambio.entries.size * 2, remoto.recalculos)
        }

    private class RemotoFalso(
        private val respuesta: Ruta? = null,
    ) : RemoteRoutingService {
        var optimizaciones = 0
            private set
        var recalculos = 0
            private set

        override suspend fun optimizar(
            planta: Coordenada,
            paradas: List<SolicitudParada>,
        ): Ruta? {
            optimizaciones++
            return respuesta
        }

        override suspend fun recalcular(
            ruta: Ruta,
            posicion: Coordenada,
            penalizacion: PenalizacionTrafico?,
            alternativa: Boolean,
            historial: List<Coordenada>,
            incidenciaGrave: Boolean,
            cargaModificada: Boolean,
        ): Ruta? {
            recalculos++
            return respuesta ?: ruta.copy(version = ruta.version + 1)
        }
    }
}
