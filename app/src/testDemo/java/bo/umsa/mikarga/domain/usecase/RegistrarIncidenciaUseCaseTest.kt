package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.A2Fixtures
import bo.umsa.mikarga.A3Fixtures
import bo.umsa.mikarga.data.fake.FakeIncidenciaRepository
import bo.umsa.mikarga.data.fake.FakeRutaRepository
import bo.umsa.mikarga.domain.model.MotivoCambio
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import bo.umsa.mikarga.domain.service.RemoteRoutingServiceLocal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ramas del registro de incidencias que alimentan el recalculo por severidad. */
@OptIn(ExperimentalCoroutinesApi::class)
class RegistrarIncidenciaUseCaseTest {
    private val reloj = A2Fixtures.RelojFijo(12_000L)
    private val notificador = A3Fixtures.NotificadorFalso()
    private val incidencias = FakeIncidenciaRepository()
    private val rutas = FakeRutaRepository(A2Fixtures.motor)
    private val recalcular =
        RecalcularRutaUseCase(
            routing = A2Fixtures.motor,
            remoto = RemoteRoutingServiceLocal(A2Fixtures.motor),
            reloj = reloj,
            notificador = notificador,
        )
    private val registrar =
        RegistrarIncidenciaUseCase(
            incidencias = incidencias,
            rutas = rutas,
            recalcular = recalcular,
            notificador = notificador,
            reloj = reloj,
        )

    @Test
    fun `una incidencia media sin ruta se guarda y notifica sin recalcular`() =
        runTest {
            val cargaId = "car-inc-media"

            val resultado =
                registrar(
                    cargaId = cargaId,
                    paradaId = "par-1",
                    tipo = TipoIncidencia.TRAFICO,
                    severidad = SeveridadIncidencia.MEDIA,
                    descripcion = "  Tráfico en la avenida  ",
                    reportadaPor = "uid_driver_001",
                )

            assertEquals("Tráfico en la avenida", resultado.incidencia.descripcion)
            assertEquals("inc-$cargaId-12", resultado.incidencia.id)
            assertEquals(cargaId, resultado.incidencia.cargaId)
            assertEquals("", resultado.incidencia.rutaId)
            assertEquals(null, resultado.incidencia.latitud)
            assertNull(resultado.recalculo)
            assertEquals(1, incidencias.listarPorCarga(cargaId).size)
            assertEquals(1, notificador.enviados.size)
        }

    @Test
    fun `una incidencia alta con ruta recalcula y guarda la version nueva`() =
        runTest {
            val cargaId = "car-inc-alta"
            val ruta = rutas.guardar(A2Fixtures.ruta(cargaId = cargaId))
            val parada = ruta.paradas.first()

            val resultado =
                registrar(
                    cargaId = cargaId,
                    paradaId = parada.id,
                    tipo = TipoIncidencia.PRODUCTO_DANADO,
                    severidad = SeveridadIncidencia.ALTA,
                    descripcion = "Producto dañado",
                    reportadaPor = "uid_driver_001",
                    rutaId = "rut-inc-manual",
                )

            assertNotNull(resultado.recalculo)
            assertEquals(MotivoCambio.INCIDENCIA_GRAVE, resultado.recalculo?.motivo)
            assertEquals("rut-inc-manual", resultado.incidencia.rutaId)
            assertEquals(parada.coordenada.latitud, resultado.incidencia.latitud ?: Double.NaN, 0.0)
            assertEquals(parada.coordenada.longitud, resultado.incidencia.longitud ?: Double.NaN, 0.0)
            assertEquals(ruta.version + 1, rutas.obtener(cargaId)?.version)
            assertTrue(notificador.enviados.size >= 2)
        }

    @Test
    fun `una incidencia sin descripcion se rechaza antes de guardar`() =
        runTest {
            val cargaId = "car-inc-vacia"

            val error =
                runCatching {
                    registrar(
                        cargaId = cargaId,
                        paradaId = null,
                        tipo = TipoIncidencia.ESTABLECIMIENTO_CERRADO,
                        severidad = SeveridadIncidencia.BAJA,
                        descripcion = "   ",
                        reportadaPor = "uid_driver_001",
                    )
                }.exceptionOrNull()

            assertNotNull(error)
            assertTrue(error?.message.orEmpty().contains("Describe"))
            assertTrue(incidencias.listarPorCarga(cargaId).isEmpty())
            assertTrue(notificador.enviados.isEmpty())
        }
}
