package bo.umsa.mikarga.data.sync

import android.content.Context
import bo.umsa.mikarga.data.repository.crearApi
import bo.umsa.mikarga.data.repository.jsonPruebas
import bo.umsa.mikarga.domain.model.Posicion
import bo.umsa.mikarga.domain.repository.PosicionRepository
import bo.umsa.mikarga.domain.service.SincronizadorPosiciones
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
import org.junit.Test
import java.time.Instant

/** Pruebas de la cola offline: orden, idempotencia y fallos HTTP. */
@OptIn(ExperimentalCoroutinesApi::class)
class SincronizadorPosicionesImplTest {
    private lateinit var servidor: MockWebServer
    private lateinit var repositorio: PosicionRepository
    private lateinit var sincronizador: SincronizadorPosicionesImpl

    @Before
    fun preparar() {
        servidor =
            MockWebServer().apply {
                start()
            }
        repositorio = mockk(relaxed = true)
        sincronizador =
            SincronizadorPosicionesImpl(
                mockk<Context>(relaxed = true),
                crearApi(servidor),
                repositorio,
            )
    }

    @After
    fun limpiar() {
        servidor.shutdown()
    }

    @Test
    fun `el lote se envia en orden de recorded_at y se marca tras confirmar`() =
        runTest {
            val temprana = posicion(id = 1L, segundo = 1_700_000_001L, clientId = "cliente-temprana")
            val tardia = posicion(id = 2L, segundo = 1_700_000_002L, clientId = "cliente-tardia")
            coEvery { repositorio.obtenerPendientes(SincronizadorPosiciones.TAMANO_LOTE) } returns
                listOf(temprana, tardia)
            responder(200, """{"saved":2,"duplicates":0,"results":[]}""")

            assertEquals(2, sincronizador.sincronizar())

            val peticion = servidor.takeRequest()
            assertEquals("/functions/v1/positions", peticion.path)
            val cuerpo =
                jsonPruebas.parseToJsonElement(
                    requireNotNull(peticion.body).readUtf8(),
                )
            val posiciones = requireNotNull(cuerpo.jsonObject["positions"]).jsonArray
            assertEquals("cliente-temprana", posiciones[0].jsonObject.campo("client_id"))
            assertEquals("cliente-tardia", posiciones[1].jsonObject.campo("client_id"))
            assertEquals(
                "car-demo-supervision-1",
                posiciones[0].jsonObject.campo("route_id"),
            )
            assertEquals(
                Instant.ofEpochSecond(1_700_000_001L).toString(),
                posiciones[0].jsonObject.campo("recorded_at"),
            )
            coVerify { repositorio.marcarSincronizadas(listOf(1L, 2L)) }
        }

    @Test
    fun `duplicados confirmados no se reenvian en la siguiente sincronizacion`() =
        runTest {
            val lote = listOf(posicion(id = 7L, segundo = 1_700_000_010L, clientId = "cliente-7"))
            coEvery { repositorio.obtenerPendientes(SincronizadorPosiciones.TAMANO_LOTE) } returns
                lote andThen
                emptyList()
            responder(
                200,
                """{"saved":0,"duplicates":1,"results":[{"clientId":"cliente-7","duplicate":true}]}""",
            )

            assertEquals(1, sincronizador.sincronizar())
            assertEquals(0, sincronizador.sincronizar())
            assertEquals(1, servidor.requestCount)
            coVerify { repositorio.marcarSincronizadas(listOf(7L)) }
        }

    @Test
    fun `un fallo HTTP no marca las posiciones como sincronizadas`() =
        runTest {
            coEvery { repositorio.obtenerPendientes(SincronizadorPosiciones.TAMANO_LOTE) } returns
                listOf(posicion(id = 3L, segundo = 1_700_000_020L, clientId = "cliente-3"))
            responder(500, """{"error":"internal_error"}""")

            try {
                sincronizador.sincronizar()
                fail("Se esperaba un error HTTP 500.")
            } catch (error: IllegalStateException) {
                assertEquals("No se pudo sincronizar: HTTP 500", error.message)
            }
            coVerify(exactly = 0) { repositorio.marcarSincronizadas(any()) }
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

    private fun posicion(
        id: Long,
        segundo: Long,
        clientId: String,
    ) = Posicion(
        id = id,
        cargaId = "car-demo-supervision-1",
        latitud = -16.5,
        longitud = -68.12,
        timestamp = segundo,
        clientId = clientId,
    )

    private fun JsonObject.campo(nombre: String): String = requireNotNull(this[nombre]).jsonPrimitive.content
}
