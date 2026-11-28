package bo.umsa.mikarga.ui.screens.rutas

import bo.umsa.mikarga.A2Fixtures
import bo.umsa.mikarga.A2Fixtures.motor
import bo.umsa.mikarga.MainDispatcherRule
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.DeteccionCambio
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoDeteccion
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.MotivoCambio
import bo.umsa.mikarga.domain.model.ResultadoPosicion
import bo.umsa.mikarga.domain.model.ResultadoRecalculo
import bo.umsa.mikarga.domain.model.SolicitudParada
import bo.umsa.mikarga.domain.repository.SimulacionRepository
import bo.umsa.mikarga.domain.service.NavegacionService
import bo.umsa.mikarga.domain.usecase.CalcularRutaUseCase
import bo.umsa.mikarga.domain.usecase.CambiarConexionUseCase
import bo.umsa.mikarga.domain.usecase.ElegirRutaAlternativaUseCase
import bo.umsa.mikarga.domain.usecase.IniciarRecorridoUseCase
import bo.umsa.mikarga.domain.usecase.MarcarParadaEntregadaUseCase
import bo.umsa.mikarga.domain.usecase.MiCargaUseCase
import bo.umsa.mikarga.domain.usecase.ObtenerRutaUseCase
import bo.umsa.mikarga.domain.usecase.RegistrarPosicionUseCase
import bo.umsa.mikarga.domain.usecase.SimularTraficoUseCase
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Pruebas del ViewModel de recorrido, sin depender del SDK de Maps. */
@OptIn(ExperimentalCoroutinesApi::class)
class RecorridoViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val conductorId = "uid_driver_001"
    private val carga = carga(EstadoCarga.ASSIGNED)
    private val ruta = A2Fixtures.ruta(cargaId = carga.id, conductorId = conductorId)

    private val miCarga = mockk<MiCargaUseCase>()
    private val obtenerRuta = mockk<ObtenerRutaUseCase>()
    private val calcularRuta = mockk<CalcularRutaUseCase>()
    private val iniciarRecorridoUC = mockk<IniciarRecorridoUseCase>()
    private val marcarParada = mockk<MarcarParadaEntregadaUseCase>()
    private val registrarPosicion = mockk<RegistrarPosicionUseCase>()
    private val simularTraficoUC = mockk<SimularTraficoUseCase>()
    private val elegirAlternativa = mockk<ElegirRutaAlternativaUseCase>()
    private val cambiarConexionUC = mockk<CambiarConexionUseCase>()
    private val simulacion = mockk<SimulacionRepository>()
    private val navegacion = mockk<NavegacionService>()
    private val conectado = Channel<Boolean>(Channel.UNLIMITED)
    private val pendientes = Channel<Int>(Channel.UNLIMITED)

    @After
    fun cerrarFlujos() {
        conectado.close()
        pendientes.close()
    }

    private fun crearViewModel(): RecorridoViewModel {
        conectado.trySend(true)
        pendientes.trySend(0)
        every { simulacion.conectado } returns conectado.receiveAsFlow()
        every { simulacion.registrosPendientes } returns pendientes.receiveAsFlow()
        coEvery { simulacion.registrarOffline() } just Runs
        coEvery { marcarParada(any(), any()) } returns ruta
        coEvery { cambiarConexionUC(any()) } answers { conectado.trySend(firstArg<Boolean>()) }
        every { navegacion.uriGoogleMaps(any(), any()) } returns "https://maps.test/ruta"
        return RecorridoViewModel(
            miCarga = miCarga,
            obtenerRuta = obtenerRuta,
            calcularRuta = calcularRuta,
            iniciarRecorrido = iniciarRecorridoUC,
            marcarParada = marcarParada,
            registrarPosicion = registrarPosicion,
            simularTrafico = simularTraficoUC,
            elegirAlternativa = elegirAlternativa,
            cambiarConexionUC = cambiarConexionUC,
            simulacion = simulacion,
            navegacion = navegacion,
            routing = motor,
            temporizador = A2Fixtures.TemporizadorInactivo,
        )
    }

    private fun prepararCarga() {
        coEvery { miCarga(conductorId) } returns carga
        coEvery { obtenerRuta(carga.id) } returns null
        coEvery { calcularRuta(carga.id) } returns ruta
        coEvery { iniciarRecorridoUC(carga.id, conductorId) } returns ruta
    }

    private fun carga(estado: EstadoCarga) =
        Carga(
            id = "car-a2-vm",
            pedidoIds = listOf("ped-a2"),
            vehiculoId = "veh-a2",
            conductorId = conductorId,
            estado = estado,
            creadaEnEpochSegundos = 1_000L,
        )

    @Test
    fun `inicializar solo permite iniciar si la carga esta asignada al conductor`() =
        runTest(mainDispatcherRule.testDispatcher) {
            prepararCarga()
            val viewModel = crearViewModel()

            viewModel.inicializar(conductorId)
            runCurrent()

            assertTrue(viewModel.estado.value.puedeIniciar)
            assertEquals(
                ruta.id,
                viewModel.estado.value.ruta
                    ?.id,
            )
            assertFalse(viewModel.estado.value.enRecorrido)
            assertNotNull(viewModel.uriSiguiente())
            assertEquals("https://maps.test/ruta", viewModel.uriSiguiente())
        }

    @Test
    fun `iniciar recorrido confirma gps y pasa la carga a IN_TRANSIT`() =
        runTest(mainDispatcherRule.testDispatcher) {
            prepararCarga()
            val viewModel = crearViewModel()
            viewModel.inicializar(conductorId)
            runCurrent()

            viewModel.confirmarGps()
            viewModel.iniciarRecorrido()
            runCurrent()

            assertTrue(viewModel.estado.value.gpsVerificado)
            assertTrue(viewModel.estado.value.enRecorrido)
            assertEquals(
                EstadoCarga.IN_TRANSIT,
                viewModel.estado.value.carga
                    ?.estado,
            )
            coVerify { iniciarRecorridoUC(carga.id, conductorId) }
        }

    @Test
    fun `avanzar paso mueve el vehiculo y marca la parada alcanzada como entregada`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val cerca =
                motor
                    .calcular(
                        A2Fixtures.planta,
                        listOf(
                            SolicitudParada(
                                "est-cerca",
                                "Tienda Cercana",
                                "Av. Cercana",
                                Coordenada(A2Fixtures.planta.latitud + 0.002, A2Fixtures.planta.longitud),
                            ),
                        ),
                        25.0,
                    ).copy(cargaId = carga.id, conductorId = conductorId)
            coEvery { miCarga(conductorId) } returns carga
            coEvery { obtenerRuta(carga.id) } returns cerca
            coEvery { iniciarRecorridoUC(carga.id, conductorId) } returns cerca
            val viewModel = crearViewModel()
            viewModel.inicializar(conductorId)
            runCurrent()
            viewModel.iniciarRecorrido()
            runCurrent()
            viewModel.cambiarVelocidad(VelocidadSimulacion.X1)
            runCurrent()

            repeat(3) { viewModel.avanzarPaso() }
            runCurrent()

            assertEquals(VelocidadSimulacion.X1, viewModel.estado.value.velocidad)
            assertTrue(viewModel.estado.value.distanciaRecorridaKm > 0.0)
            assertEquals(
                EstadoParada.ENTREGADA,
                viewModel.estado.value.ruta
                    ?.paradas
                    ?.first()
                    ?.estado,
            )
            coVerify { marcarParada(cerca.id, "par-1-est-cerca") }
        }

    @Test
    fun `simular desvio registra dos posiciones y aplica el recalculo`() =
        runTest(mainDispatcherRule.testDispatcher) {
            prepararCarga()
            val viewModel = crearViewModel()
            viewModel.inicializar(conductorId)
            runCurrent()
            val recalculada = ruta.copy(version = ruta.version + 1)
            val recalculo =
                ResultadoRecalculo(
                    ruta = recalculada,
                    motivo = MotivoCambio.DESVIO,
                    tiempoMs = 120L,
                    cumpleObjetivo = true,
                )
            var llamadas = 0
            coEvery { registrarPosicion(any(), any(), any(), any(), any()) } answers {
                llamadas++
                if (llamadas == 1) {
                    ResultadoPosicion(
                        estado = EstadoDeteccion(1),
                        deteccion = DeteccionCambio(false, null, EstadoDeteccion(1), 500.0, false),
                    )
                } else {
                    ResultadoPosicion(
                        estado = EstadoDeteccion(2),
                        deteccion = DeteccionCambio(true, MotivoCambio.DESVIO, EstadoDeteccion(2), 500.0, false),
                        recalculo = recalculo,
                    )
                }
            }

            viewModel.simularDesvio()

            assertEquals(2, llamadas)
            assertEquals(recalculo, viewModel.estado.value.ultimoRecalculo)
            assertEquals(
                recalculada.id,
                viewModel.estado.value.ruta
                    ?.id,
            )
            assertEquals(2, viewModel.estado.value.estadoDeteccion.posicionesFueraRutaConsecutivas)
            assertTrue(
                viewModel.estado.value.mensaje
                    .orEmpty()
                    .contains("Ruta actualizada en 120 ms"),
            )
        }

    @Test
    fun `simular trafico ofrece alternativa y se puede elegir`() =
        runTest(mainDispatcherRule.testDispatcher) {
            prepararCarga()
            val viewModel = crearViewModel()
            viewModel.inicializar(conductorId)
            runCurrent()
            val alternativa = ruta.copy(id = "rut-alternativa", version = ruta.version + 1)
            val resultado =
                ResultadoRecalculo(
                    ruta = ruta.copy(version = ruta.version + 1),
                    motivo = MotivoCambio.TRAFICO,
                    tiempoMs = 200L,
                    cumpleObjetivo = true,
                    alternativa = alternativa,
                )
            coEvery { simularTraficoUC(any(), any()) } returns resultado
            coEvery { elegirAlternativa(any()) } returns alternativa

            viewModel.simularTrafico()
            assertEquals(
                alternativa.id,
                viewModel.estado.value.alternativa
                    ?.id,
            )

            viewModel.elegirRutaAlternativa()
            assertEquals(
                alternativa.id,
                viewModel.estado.value.ruta
                    ?.id,
            )
            assertEquals(null, viewModel.estado.value.alternativa)
            assertEquals(
                MotivoCambio.ELECCION_ALTERNATIVA,
                viewModel.estado.value.ultimoRecalculo
                    ?.motivo,
            )
        }

    @Test
    fun `simular perdida de conexion muestra banner y al reactivar limpia pendientes`() =
        runTest(mainDispatcherRule.testDispatcher) {
            prepararCarga()
            val viewModel = crearViewModel()
            viewModel.inicializar(conductorId)
            runCurrent()

            viewModel.cambiarConexion(false)
            runCurrent()
            pendientes.trySend(3)
            runCurrent()
            assertFalse(viewModel.estado.value.conectado)
            assertEquals(3, viewModel.estado.value.registrosPendientes)
            assertTrue(
                viewModel.estado.value.mensaje
                    .orEmpty()
                    .contains("Sin conexión"),
            )

            viewModel.cambiarConexion(true)
            runCurrent()
            pendientes.trySend(0)
            runCurrent()

            assertTrue(viewModel.estado.value.conectado)
            assertEquals(0, viewModel.estado.value.registrosPendientes)
        }
}
