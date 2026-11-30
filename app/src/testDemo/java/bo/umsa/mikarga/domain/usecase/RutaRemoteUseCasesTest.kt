package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.A2Fixtures
import bo.umsa.mikarga.A3Fixtures
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.EstadoDeteccion
import bo.umsa.mikarga.domain.model.MotivoCambio
import bo.umsa.mikarga.domain.model.PenalizacionTrafico
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SolicitudParada
import bo.umsa.mikarga.domain.model.Tramo
import bo.umsa.mikarga.domain.repository.PosicionRepository
import bo.umsa.mikarga.domain.repository.RutaRepository
import bo.umsa.mikarga.domain.service.RemoteRoutingService
import bo.umsa.mikarga.domain.service.RoutingService
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifica que B3 prefiera el motor remoto sin perder el respaldo local. */
@OptIn(ExperimentalCoroutinesApi::class)
class RutaRemoteUseCasesTest {
    private val ruta = A2Fixtures.ruta()
    private val posicion = ruta.planta

    @Test
    fun `recalcular usa la respuesta remota cuando esta disponible`() =
        runTest {
            val remoto = RemoteFalso(ruta.copy(id = "ruta-remota"))
            val local = LocalConConteo()

            val resultado =
                RecalcularRutaUseCase(
                    routing = local,
                    remoto = remoto,
                    reloj = A2Fixtures.RelojFijo(),
                    notificador = A3Fixtures.NotificadorFalso(),
                )(ruta, posicion, MotivoCambio.DESVIO)

            assertEquals("ruta-remota", resultado.ruta.id)
            assertEquals(0, local.recalculos)
        }

    @Test
    fun `recalcular cae al motor local si el remoto no responde`() =
        runTest {
            val remoto = RemoteFalso(null)
            val local = LocalConConteo()

            val resultado =
                RecalcularRutaUseCase(
                    routing = local,
                    remoto = remoto,
                    reloj = A2Fixtures.RelojFijo(),
                    notificador = A3Fixtures.NotificadorFalso(),
                )(ruta, posicion, MotivoCambio.DESVIO)

            assertEquals(ruta.version + 1, resultado.ruta.version)
            assertEquals(1, local.recalculos)
        }

    @Test
    fun `el trafico solicita alternativas al endpoint remoto`() =
        runTest {
            val remoto = RemoteFalso(ruta.copy(id = "ruta-remota"))
            val penalizacion =
                PenalizacionTrafico(
                    tramo = Tramo(posicion, ruta.siguiente?.coordenada ?: posicion),
                    minutosExtra = 15,
                )

            val resultado =
                RecalcularRutaUseCase(
                    routing = LocalConConteo(),
                    remoto = remoto,
                    reloj = A2Fixtures.RelojFijo(),
                    notificador = A3Fixtures.NotificadorFalso(),
                )(
                    ruta = ruta,
                    posicion = posicion,
                    motivo = MotivoCambio.TRAFICO,
                    penalizacion = penalizacion,
                )

            assertEquals("ruta-remota", resultado.ruta.id)
            assertEquals("ruta-remota", resultado.alternativa?.id)
            assertTrue(remoto.alternativasSolicitadas.contains(true))
        }

    @Test
    fun `registrar posicion reenvia la lectura anterior y las banderas al remoto`() =
        runTest {
            val anterior = Coordenada(-16.49, -68.11)
            val actual = Coordenada(-16.51, -68.13)
            val remoto = RemoteFalso(ruta.copy(id = "ruta-remota"))
            val posiciones = mockk<PosicionRepository>(relaxed = true)
            val rutasRepositorio = mockk<RutaRepository>(relaxed = true)
            val registrar =
                RegistrarPosicionUseCase(
                    posiciones = posiciones,
                    rutas = rutasRepositorio,
                    recalcular =
                        RecalcularRutaUseCase(
                            routing = LocalConConteo(),
                            remoto = remoto,
                            reloj = A2Fixtures.RelojFijo(),
                            notificador = A3Fixtures.NotificadorFalso(),
                        ),
                    reloj = A2Fixtures.RelojFijo(),
                )

            registrar(
                ruta = ruta,
                posicion = actual,
                estado = EstadoDeteccion(posicionAnterior = anterior),
                incidenciaGrave = true,
                cargaModificada = true,
            )

            assertEquals(listOf(anterior), remoto.historialEnviado)
            assertTrue(remoto.incidenciasGraves.contains(true))
            assertTrue(remoto.cargasModificadas.contains(true))
            coVerify { posiciones.guardar(any()) }
            coVerify { rutasRepositorio.guardar(any()) }
        }

    @Test
    fun `un desvio continuo solo provoca un recalculo y una notificacion`() =
        runTest {
            val fuera = Coordenada(ruta.planta.latitud + 0.01, ruta.planta.longitud + 0.01)
            val remoto = RemoteFalso(ruta.copy(version = ruta.version + 1))
            val notificador = A3Fixtures.NotificadorFalso()
            val registrar =
                RegistrarPosicionUseCase(
                    posiciones = mockk<PosicionRepository>(relaxed = true),
                    rutas = mockk<RutaRepository>(relaxed = true),
                    recalcular =
                        RecalcularRutaUseCase(
                            routing = LocalConConteo(),
                            remoto = remoto,
                            reloj = A2Fixtures.RelojFijo(),
                            notificador = notificador,
                        ),
                    reloj = A2Fixtures.RelojFijo(),
                )

            val primera = registrar(ruta, fuera, EstadoDeteccion())
            val segunda = registrar(ruta, fuera, primera.estado)
            val tercera = registrar(ruta, fuera, segunda.estado)

            assertFalse(primera.deteccion.hayCambio)
            assertTrue(segunda.recalculo != null)
            assertFalse(tercera.deteccion.hayCambio)
            assertTrue(segunda.estado.desvioActivo)
            assertEquals(1, remoto.recalculos)
            assertEquals(1, notificador.enviados.size)
        }

    /** Motor local que registra cuantas veces se usa como respaldo. */
    private class LocalConConteo : RoutingService {
        var recalculos: Int = 0
            private set

        override fun calcular(
            planta: Coordenada,
            paradas: List<SolicitudParada>,
            velocidadKmH: Double,
        ): Ruta = A2Fixtures.motor.calcular(planta, paradas, velocidadKmH)

        override fun recalcular(
            ruta: Ruta,
            posicion: Coordenada,
            velocidadKmH: Double,
            penalizacion: PenalizacionTrafico?,
            alternativa: Boolean,
        ): Ruta {
            recalculos++
            return A2Fixtures.motor.recalcular(
                ruta = ruta,
                posicion = posicion,
                velocidadKmH = velocidadKmH,
                penalizacion = penalizacion,
                alternativa = alternativa,
            )
        }

        override fun distanciaMetros(
            origen: Coordenada,
            destino: Coordenada,
        ): Double = A2Fixtures.motor.distanciaMetros(origen, destino)
    }

    /** Servidor remoto determinista: devuelve null para simular falta de red. */
    private class RemoteFalso(
        private val respuesta: Ruta?,
    ) : RemoteRoutingService {
        val alternativasSolicitadas = mutableListOf<Boolean>()
        var recalculos: Int = 0
            private set
        val historialEnviado = mutableListOf<Coordenada>()
        val incidenciasGraves = mutableListOf<Boolean>()
        val cargasModificadas = mutableListOf<Boolean>()

        override suspend fun optimizar(
            planta: Coordenada,
            paradas: List<SolicitudParada>,
        ): Ruta? = respuesta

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
            alternativasSolicitadas.add(alternativa)
            historialEnviado.addAll(historial)
            incidenciasGraves.add(incidenciaGrave)
            cargasModificadas.add(cargaModificada)
            return respuesta
        }
    }
}
