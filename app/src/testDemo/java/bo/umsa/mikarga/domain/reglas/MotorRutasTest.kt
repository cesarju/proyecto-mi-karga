package bo.umsa.mikarga.domain.reglas

import bo.umsa.mikarga.A2Fixtures
import bo.umsa.mikarga.A3Fixtures
import bo.umsa.mikarga.data.fake.NavegacionLocal
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.EstadoDeteccion
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.MotivoCambio
import bo.umsa.mikarga.domain.model.ParametrosRuta
import bo.umsa.mikarga.domain.model.PenalizacionTrafico
import bo.umsa.mikarga.domain.model.Tramo
import bo.umsa.mikarga.domain.service.Reloj
import bo.umsa.mikarga.domain.service.RemoteRoutingServiceLocal
import bo.umsa.mikarga.domain.usecase.RecalcularRutaUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLEncoder

/** Pruebas exhaustivas del motor de rutas local y sus reglas. */
@OptIn(ExperimentalCoroutinesApi::class)
class MotorRutasTest {
    private val motor = A2Fixtures.motor

    @Test
    fun `haversine calcula la distancia entre coordenadas`() {
        val origen = Coordenada(0.0, 0.0)
        val destino = Coordenada(0.0, 1.0)

        val metros = GeometriaRutas.distanciaMetros(origen, destino)

        assertEquals(111_194.9, metros, 1.0)
        assertEquals(0.0, GeometriaRutas.distanciaMetros(origen, origen), 0.0001)
    }

    @Test
    fun `la distancia minima al trazado considera segmentos no solo vertices`() {
        val trazado = listOf(Coordenada(0.0, 0.0), Coordenada(0.0, 1.0))

        val metros = GeometriaRutas.distanciaAPolilinea(Coordenada(0.001, 0.5), trazado)

        assertEquals(111.2, metros, 2.0)
    }

    @Test
    fun `el trazado hacia la siguiente parada sigue las calles del recorrido`() {
        val origen = Coordenada(0.0, 0.0)
        val esquina = Coordenada(0.0, 0.5)
        val destino = Coordenada(0.0, 1.0)
        val trazado = listOf(origen, esquina, destino)

        val subtrazado = GeometriaRutas.subtrazado(origen, destino, trazado)

        assertEquals(listOf(origen, esquina, destino), subtrazado)
    }

    @Test
    fun `sin geometria vial el trazado hacia la parada es directo`() {
        val origen = Coordenada(0.0, 0.0)
        val destino = Coordenada(0.0, 1.0)

        val subtrazado = GeometriaRutas.subtrazado(origen, destino, listOf(origen, destino))

        assertEquals(listOf(origen, destino), subtrazado)
    }

    @Test
    fun `el ETA respeta la velocidad urbana configurable`() {
        val lento = motor.calcular(A2Fixtures.planta, A2Fixtures.solicitudes, 25.0)
        val rapido = motor.calcular(A2Fixtures.planta, A2Fixtures.solicitudes, 50.0)

        assertTrue(lento.etaTotalMinutos > rapido.etaTotalMinutos)
        assertTrue(kotlin.math.abs(lento.etaTotalMinutos / 2 - rapido.etaTotalMinutos) <= 1)
    }

    @Test
    fun `vecino mas cercano ordena desde la planta con distancia y ETA acumulados`() {
        val ruta = motor.calcular(A2Fixtures.planta, A2Fixtures.solicitudes, ParametrosRuta.VELOCIDAD_URBANA_KMH)

        assertEquals(listOf("est-2", "est-1", "est-3"), ruta.paradas.map { it.establecimientoId })
        assertEquals(listOf(1, 2, 3), ruta.paradas.map { it.orden })

        var anteriorKm = 0.0
        var anteriorEta = 0
        ruta.paradas.forEach { parada ->
            assertTrue(parada.distanciaAcumuladaKm >= anteriorKm)
            assertTrue(parada.etaMinutosAcumulado >= anteriorEta)
            assertEquals(
                kotlin.math.ceil(parada.distanciaAcumuladaKm / 25.0 * 60.0).toInt(),
                parada.etaMinutosAcumulado,
            )
            anteriorKm = parada.distanciaAcumuladaKm
            anteriorEta = parada.etaMinutosAcumulado
        }
        assertEquals(ruta.paradas.last().distanciaAcumuladaKm, ruta.distanciaTotalKm, 0.0001)
        assertEquals(ruta.paradas.last().etaMinutosAcumulado, ruta.etaTotalMinutos)
    }

    @Test
    fun `una sola posicion fuera de ruta no dispara cambio relevante`() {
        val ruta = A2Fixtures.ruta()
        val fuera = Coordenada(ruta.planta.latitud + 0.01, ruta.planta.longitud + 0.01)

        val primera = DetectorCambiosRelevantes.evaluar(fuera, ruta, EstadoDeteccion())

        assertFalse(primera.hayCambio)
        assertFalse(primera.dentroDeRuta)
        assertTrue(primera.distanciaFueraRutaMetros > ParametrosRuta.UMBRAL_DESVIO_METROS)
        assertEquals(1, primera.estado.posicionesFueraRutaConsecutivas)
    }

    @Test
    fun `dos posiciones consecutivas fuera de ruta disparan desvio`() {
        val ruta = A2Fixtures.ruta()
        val fuera = Coordenada(ruta.planta.latitud + 0.01, ruta.planta.longitud + 0.01)

        val primera = DetectorCambiosRelevantes.evaluar(fuera, ruta, EstadoDeteccion())
        val segunda = DetectorCambiosRelevantes.evaluar(fuera, ruta, primera.estado)

        assertFalse(primera.hayCambio)
        assertTrue(segunda.hayCambio)
        assertEquals(MotivoCambio.DESVIO, segunda.motivo)
        assertEquals(2, segunda.estado.posicionesFueraRutaConsecutivas)
    }

    @Test
    fun `un desvio activo no repite avisos hasta volver a la ruta`() {
        val ruta = A2Fixtures.ruta()
        val fuera = Coordenada(ruta.planta.latitud + 0.01, ruta.planta.longitud + 0.01)

        val primera = DetectorCambiosRelevantes.evaluar(fuera, ruta, EstadoDeteccion())
        val segunda = DetectorCambiosRelevantes.evaluar(fuera, ruta, primera.estado)
        val tercera = DetectorCambiosRelevantes.evaluar(fuera, ruta, segunda.estado)
        val dentro = DetectorCambiosRelevantes.evaluar(ruta.planta, ruta, tercera.estado)
        val nuevoDesvio = DetectorCambiosRelevantes.evaluar(fuera, ruta, dentro.estado)
        val confirmado = DetectorCambiosRelevantes.evaluar(fuera, ruta, nuevoDesvio.estado)

        assertTrue(segunda.hayCambio)
        assertTrue(segunda.estado.desvioActivo)
        assertFalse(tercera.hayCambio)
        assertTrue(tercera.estado.desvioActivo)
        assertFalse(dentro.estado.desvioActivo)
        assertFalse(nuevoDesvio.hayCambio)
        assertTrue(confirmado.hayCambio)
        assertEquals(MotivoCambio.DESVIO, confirmado.motivo)
    }

    @Test
    fun `volver a la ruta reinicia el contador de posiciones fuera`() {
        val ruta = A2Fixtures.ruta()
        val fuera = Coordenada(ruta.planta.latitud + 0.01, ruta.planta.longitud + 0.01)

        val primera = DetectorCambiosRelevantes.evaluar(fuera, ruta, EstadoDeteccion())
        val dentro = DetectorCambiosRelevantes.evaluar(ruta.planta, ruta, primera.estado)

        assertTrue(dentro.dentroDeRuta)
        assertEquals(0, dentro.estado.posicionesFueraRutaConsecutivas)
    }

    @Test
    fun `incidencia grave y cambio de carga disparan de inmediato`() {
        val ruta = A2Fixtures.ruta()

        val grave =
            DetectorCambiosRelevantes.evaluar(
                ruta.planta,
                ruta,
                EstadoDeteccion(),
                incidenciaGrave = true,
            )
        val cambiada =
            DetectorCambiosRelevantes.evaluar(
                ruta.planta,
                ruta,
                EstadoDeteccion(),
                cargaModificada = true,
            )

        assertEquals(MotivoCambio.INCIDENCIA_GRAVE, grave.motivo)
        assertEquals(MotivoCambio.CAMBIO_CARGA, cambiada.motivo)
        assertTrue(grave.hayCambio)
        assertTrue(cambiada.hayCambio)
    }

    @Test
    fun `el recalculo reordena solo pendientes y conserva las entregadas`() =
        runTest {
            val ruta = A2Fixtures.ruta(estadoPrimera = EstadoParada.ENTREGADA)
            val entregada = ruta.paradas.first()
            val posicion = A2Fixtures.solicitudes.last().coordenada

            val recalculada = motor.recalcular(ruta, posicion, 25.0)

            assertEquals(entregada, recalculada.paradas.first())
            assertEquals(EstadoParada.ENTREGADA, recalculada.paradas.first().estado)
            assertEquals(ruta.version + 1, recalculada.version)
            assertEquals(ruta.paradas.size, recalculada.paradas.size)
            assertEquals(listOf(1, 2, 3), recalculada.paradas.map { it.orden })
            assertEquals(listOf("est-3", "est-1"), recalculada.pendientes.map { it.establecimientoId })
        }

    @Test
    fun `el recalculo mide su tiempo y compara con el objetivo de cinco segundos`() =
        runTest {
            val ruta = A2Fixtures.ruta()
            val posicion = ruta.planta

            val rapido =
                RecalcularRutaUseCase(
                    motor,
                    RemoteRoutingServiceLocal(motor),
                    RelojSecuencial(100L, 260L, 5_000L),
                    A3Fixtures.NotificadorFalso(),
                )(
                    ruta,
                    posicion,
                    MotivoCambio.DESVIO,
                )
            val lento =
                RecalcularRutaUseCase(
                    motor,
                    RemoteRoutingServiceLocal(motor),
                    RelojSecuencial(0L, 6_000L, 5_000L),
                    A3Fixtures.NotificadorFalso(),
                )(
                    ruta,
                    posicion,
                    MotivoCambio.DESVIO,
                )

            assertEquals(160L, rapido.tiempoMs)
            assertTrue(rapido.cumpleObjetivo)
            assertEquals(6_000L, lento.tiempoMs)
            assertFalse(lento.cumpleObjetivo)
            assertEquals(ParametrosRuta.OBJETIVO_RECALCULO_MS, 5_000L)
        }

    @Test
    fun `el trafico ofrece una alternativa que cambia el primer destino`() =
        runTest {
            val ruta = A2Fixtures.ruta()
            val penalizacion =
                PenalizacionTrafico(
                    tramo = Tramo(ruta.planta, ruta.siguiente?.coordenada ?: ruta.planta),
                    minutosExtra = 15,
                )

            val resultado =
                RecalcularRutaUseCase(
                    motor,
                    RemoteRoutingServiceLocal(motor),
                    A2Fixtures.RelojFijo(),
                    A3Fixtures.NotificadorFalso(),
                )(
                    ruta = ruta,
                    posicion = ruta.planta,
                    motivo = MotivoCambio.TRAFICO,
                    penalizacion = penalizacion,
                )

            val alternativa = resultado.alternativa
            assertNotNull(alternativa)
            assertNotEquals(
                resultado.ruta.paradas
                    .first()
                    .establecimientoId,
                alternativa?.paradas?.first()?.establecimientoId,
            )
            assertTrue(resultado.ruta.etaTotalMinutos >= 15)
        }

    @Test
    fun `interpolar recorre el trazado desde la planta hasta la ultima parada`() {
        val ruta = A2Fixtures.ruta()
        val total = InterpoladorRuta.distanciaTotalMetros(ruta)

        assertEquals(ruta.planta, InterpoladorRuta.puntoEn(ruta, 0.0))
        assertEquals(ruta.paradas.last().coordenada, InterpoladorRuta.puntoEn(ruta, total))
        val mitad = InterpoladorRuta.puntoEn(ruta, total / 2)
        assertNotEquals(ruta.planta, mitad)
        assertNotEquals(ruta.paradas.last().coordenada, mitad)
    }

    @Test
    fun `navegacion es un componente separado del motor de rutas`() {
        val navegacion = NavegacionLocal()
        val ruta = A2Fixtures.ruta()
        val posicion = Coordenada(-16.5, -68.12)

        val trazado = navegacion.trazadoHaciaSiguiente(ruta, posicion)
        val uriDestino = navegacion.uriGoogleMaps(ruta.siguiente?.coordenada ?: ruta.planta, "Tienda Norte")
        val uriCompleta = navegacion.uriGoogleMaps(ruta, posicion)

        assertEquals(posicion, trazado.first())
        assertEquals(ruta.siguiente?.coordenada, trazado.last())
        assertTrue(uriDestino.startsWith("https://www.google.com/maps/dir/"))
        assertTrue(uriDestino.contains("Tienda+Norte"))

        val pendientes = ruta.pendientes
        val textoOrigen = URLEncoder.encode("-16.500000,-68.120000", "UTF-8")
        val textoDestino = URLEncoder.encode(texto(pendientes.last().coordenada), "UTF-8")
        val textoWaypoints =
            URLEncoder.encode(pendientes.dropLast(1).joinToString("|") { texto(it.coordenada) }, "UTF-8")
        assertTrue(uriCompleta.startsWith("https://www.google.com/maps/dir/"))
        assertTrue(uriCompleta.contains("origin=$textoOrigen"))
        assertTrue(uriCompleta.contains("waypoints=$textoWaypoints"))
        assertTrue(uriCompleta.contains("destination=$textoDestino"))
        assertTrue(uriCompleta.contains("destination_name=${URLEncoder.encode(pendientes.last().nombre, "UTF-8")}"))
    }

    private fun texto(coordenada: Coordenada): String =
        String.format(java.util.Locale.US, "%.6f,%.6f", coordenada.latitud, coordenada.longitud)

    private class RelojSecuencial(
        vararg val tiempos: Long,
    ) : Reloj {
        private var indice = 0

        override fun ahoraMillis(): Long = tiempos[indice++]
    }
}
