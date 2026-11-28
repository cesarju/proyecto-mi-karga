package bo.umsa.mikarga.data.sync

import android.content.Context
import bo.umsa.mikarga.data.auth.SessionStore
import bo.umsa.mikarga.data.local.dao.EntregaPendienteDao
import bo.umsa.mikarga.data.local.dao.EvidenciaPendienteDao
import bo.umsa.mikarga.data.local.dao.IncidenciaPendienteDao
import bo.umsa.mikarga.data.local.dto.aJson
import bo.umsa.mikarga.data.local.entity.EntregaPendienteEntity
import bo.umsa.mikarga.data.local.entity.EvidenciaPendienteEntity
import bo.umsa.mikarga.data.local.entity.IncidenciaPendienteEntity
import bo.umsa.mikarga.data.repository.SesionMemoria
import bo.umsa.mikarga.data.repository.crearApi
import bo.umsa.mikarga.data.repository.jsonPruebas
import bo.umsa.mikarga.domain.model.CantidadEntregada
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.service.SincronizadorEntregas
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Orden de envio, idempotencia por clientId y backoff de la cola B4. */
@OptIn(ExperimentalCoroutinesApi::class)
class SincronizadorEntregasImplTest {
    @get:Rule
    val temporal = TemporaryFolder()

    private lateinit var servidor: MockWebServer
    private lateinit var entregasDao: EntregaPendienteDao
    private lateinit var evidenciasDao: EvidenciaPendienteDao
    private lateinit var incidenciasDao: IncidenciaPendienteDao
    private lateinit var sincronizador: SincronizadorEntregasImpl

    @Before
    fun preparar() {
        servidor = MockWebServer().apply { start() }
        entregasDao = mockk(relaxed = true)
        evidenciasDao = mockk(relaxed = true)
        incidenciasDao = mockk(relaxed = true)
        val sesion: SessionStore = SesionMemoria()
        (sesion as SesionMemoria).guardar(
            Sesion(
                uid = UID,
                idToken = "token",
                refreshToken = "refresh",
                expiraEnEpochSegundos = 0L,
                usuario = Usuario(UID, "Juan", "jquispe", "j@mikarga.test", Rol.DRIVER),
            ),
        )
        sincronizador =
            SincronizadorEntregasImpl(
                mockk<Context>(relaxed = true),
                crearApi(servidor),
                entregasDao,
                evidenciasDao,
                incidenciasDao,
                sesion,
                jsonPruebas,
            )
    }

    @After
    fun limpiar() {
        servidor.shutdown()
    }

    @Test
    fun `evidencias entregas e incidencias se envian en ese orden y se marcan`() =
        runTest {
            val archivo = temporal.newFile("evidencia.jpg")
            archivo.writeText("jpeg-de-prueba")
            val evidencia = evidencia(archivo.absolutePath)
            coEvery { evidenciasDao.obtenerPendientes(SincronizadorEntregas.TAMANO_LOTE) } returns
                listOf(evidencia)
            coEvery { evidenciasDao.porEntrega(ENTREGA_ID) } returns
                listOf(evidencia.copy(rutaRemota = RUTA_REMOTA))
            coEvery { entregasDao.obtenerPendientes(SincronizadorEntregas.TAMANO_LOTE) } returns
                listOf(entrega())
            coEvery { incidenciasDao.obtenerPendientes(SincronizadorEntregas.TAMANO_LOTE) } returns
                listOf(incidencia())
            responder(200, "{}")
            responder(200, """{"id":"$ENTREGA_ID","duplicate":false,"status":"partial"}""")
            responder(200, "{}")

            assertEquals(3, sincronizador.sincronizar())

            val subida = servidor.takeRequest()
            assertEquals("PUT", subida.method)
            assertEquals("/storage/v1/object/evidences/$RUTA_REMOTA", subida.path)

            val entregaEnviada = servidor.takeRequest()
            assertEquals("/functions/v1/deliveries/sync", entregaEnviada.path)
            val cuerpoEntrega = jsonPruebas.parseToJsonElement(entregaEnviada.body.readUtf8()).jsonObject
            assertEquals(ENTREGA_ID, cuerpoEntrega.campo("clientId"))
            assertEquals("par-demo-001", cuerpoEntrega.campo("stopId"))
            assertEquals("partial", cuerpoEntrega.campo("status"))
            assertEquals(RUTA_REMOTA, cuerpoEntrega.campo("evidencePath"))
            val items = requireNotNull(cuerpoEntrega["items"]).jsonArray
            assertEquals("prod-leche-001", items[0].jsonObject.campo("productId"))
            assertEquals("8", items[0].jsonObject.campo("qtyDelivered"))
            assertEquals("4", items[0].jsonObject.campo("qtyPending"))

            val incidenciaEnviada = servidor.takeRequest()
            assertEquals("/functions/v1/deliveries/incidents", incidenciaEnviada.path)
            val cuerpoIncidencia =
                jsonPruebas.parseToJsonElement(incidenciaEnviada.body.readUtf8()).jsonObject
            assertEquals(INCIDENCIA_ID, cuerpoIncidencia.campo("clientId"))
            assertEquals("rut-1", cuerpoIncidencia.campo("routeId"))
            assertEquals("retraso", cuerpoIncidencia.campo("type"))
            assertEquals("high", cuerpoIncidencia.campo("severity"))
            val posicion = requireNotNull(cuerpoIncidencia["position"]).jsonObject
            assertEquals("-16.5", posicion.campo("lat"))

            coVerify { evidenciasDao.marcarSubida(10L, RUTA_REMOTA) }
            coVerify { entregasDao.marcarSincronizadas(listOf(20L)) }
            coVerify { incidenciasDao.marcarSincronizadas(listOf(30L)) }
        }

    @Test
    fun `un fallo al subir evidencia detiene el lote y no marca entregas`() =
        runTest {
            val archivo = temporal.newFile("evidencia.jpg")
            archivo.writeText("jpeg-de-prueba")
            coEvery { evidenciasDao.obtenerPendientes(SincronizadorEntregas.TAMANO_LOTE) } returns
                listOf(evidencia(archivo.absolutePath))
            responder(500, """{"error":"storage_error"}""")

            try {
                sincronizador.sincronizar()
                fail("Se esperaba un error HTTP 500.")
            } catch (error: IllegalStateException) {
                assertEquals(
                    "No se pudo subir la evidencia $EVIDENCIA_ID: HTTP 500",
                    error.message,
                )
            }

            assertEquals(1, servidor.requestCount)
            coVerify(exactly = 0) { entregasDao.marcarSincronizadas(any()) }
            coVerify(exactly = 0) { incidenciasDao.marcarSincronizadas(any()) }
        }

    @Test
    fun `sin registros pendientes no se hacen peticiones`() =
        runTest {
            coEvery { evidenciasDao.obtenerPendientes(any()) } returns emptyList()
            coEvery { entregasDao.obtenerPendientes(any()) } returns emptyList()
            coEvery { incidenciasDao.obtenerPendientes(any()) } returns emptyList()

            assertEquals(0, sincronizador.sincronizar())
            assertEquals(0, servidor.requestCount)
        }

    private fun responder(
        codigo: Int,
        cuerpo: String,
    ) {
        servidor.enqueue(
            MockResponse()
                .setResponseCode(codigo)
                .setHeader("Content-Type", "application/json")
                .setBody(cuerpo),
        )
    }

    private fun evidencia(uriLocal: String) =
        EvidenciaPendienteEntity(
            id = 10L,
            clientId = EVIDENCIA_ID,
            entregaClientId = ENTREGA_ID,
            tipo = "FOTO_CAMARA",
            uriLocal = uriLocal,
        )

    private fun entrega() =
        EntregaPendienteEntity(
            id = 20L,
            clientId = ENTREGA_ID,
            cargaId = "car-1",
            paradaId = "par-demo-001",
            establecimientoId = "est-1",
            resultado = "partial",
            receptor = "Ana",
            cantidadesJson =
                listOf(CantidadEntregada("prod-leche-001", "Leche entera", 12, 8, 4))
                    .aJson(jsonPruebas),
            evidenciasJson = "[]",
            firmaJson = null,
            incidenciaJson = INCIDENCIA_ID,
            creadoEn = 1_700_000_000_000L,
        )

    private fun incidencia() =
        IncidenciaPendienteEntity(
            id = 30L,
            clientId = INCIDENCIA_ID,
            cargaId = "car-1",
            rutaId = "rut-1",
            tipo = "TRAFICO",
            severidad = "ALTA",
            descripcion = "Retraso por trafico",
            latitud = -16.5,
            longitud = -68.12,
        )

    private fun JsonObject.campo(nombre: String): String = requireNotNull(this[nombre]).jsonPrimitive.content

    private companion object {
        const val UID = "uid_driver_001"
        const val ENTREGA_ID = "70000000-0000-4000-8000-000000000001"
        const val EVIDENCIA_ID = "70000000-0000-4000-8000-000000000002"
        const val INCIDENCIA_ID = "70000000-0000-4000-8000-000000000003"
        const val RUTA_REMOTA = "uid_driver_001/$ENTREGA_ID/$EVIDENCIA_ID.jpg"
    }
}
