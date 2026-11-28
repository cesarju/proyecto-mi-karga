package bo.umsa.mikarga.data.remote

import bo.umsa.mikarga.data.repository.crearApi
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

/** Supervisión e historial remotos: mapeo del contrato B4 al dominio. */
@OptIn(ExperimentalCoroutinesApi::class)
class RemotosB4Test {
    private lateinit var servidor: MockWebServer

    @Before
    fun preparar() {
        servidor = MockWebServer().apply { start() }
    }

    @After
    fun limpiar() {
        servidor.shutdown()
    }

    @Test
    fun `supervision devuelve solo los datos que expone el backend`() =
        runTest {
            responder(
                """{"drivers":[{"driverId":"uid_driver_001","driverName":"Juan",
                    "loadId":"car-1","routeId":"rut-1","version":5,
                    "nextStopId":"par-2","nextStoreId":"est-2","eta":"18 min"}]}""",
            )

            val conductores = SupervisionRemotaImpl(crearApi(servidor)).conductoresActivos()

            assertEquals("/functions/v1/deliveries/supervision", servidor.takeRequest().path)
            val conductor = conductores.single()
            assertEquals("uid_driver_001", conductor.conductorId)
            assertEquals("Juan", conductor.nombre)
            assertEquals("car-1", conductor.cargaId)
            assertEquals("rut-1", conductor.rutaId)
            assertEquals(5, conductor.version)
            assertEquals("par-2", conductor.siguienteParadaId)
            assertEquals("est-2", conductor.siguienteEstablecimientoId)
            assertEquals("18 min", conductor.eta)
        }

    @Test
    fun `el historial incorpora las urls firmadas de evidencias`() =
        runTest {
            responder(
                """{"deliveries":[{"id":"ent-1","status":"partial",
                    "createdAt":"2026-11-28T10:00:00Z","loadId":"car-1","storeId":"est-1",
                    "evidenceUrl":"https://firmada/evidencia","signatureUrl":"https://firmada/firma"}]}""",
            )

            val entregas = HistorialEntregasRemotoImpl(crearApi(servidor)).listar("car-1")

            val peticion = servidor.takeRequest()
            assertEquals("/functions/v1/deliveries/history", peticion.path?.substringBefore("?"))
            assertEquals("car-1", peticion.requestUrl?.queryParameter("load_id"))
            val entrega = entregas.single()
            assertEquals("ent-1", entrega.id)
            assertEquals(ResultadoEntrega.PARCIAL, entrega.resultado)
            assertEquals("car-1", entrega.cargaId)
            assertNotNull(entrega.creadaEnEpochSegundos)
            assertEquals(
                listOf("https://firmada/evidencia", "https://firmada/firma"),
                entrega.evidenciasUrl,
            )
        }

    private fun responder(cuerpo: String) {
        servidor.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody(cuerpo),
        )
    }
}
