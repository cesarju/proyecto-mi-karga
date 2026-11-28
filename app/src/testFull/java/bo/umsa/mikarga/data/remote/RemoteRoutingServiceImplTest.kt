package bo.umsa.mikarga.data.remote

import bo.umsa.mikarga.data.repository.crearApi
import bo.umsa.mikarga.data.repository.jsonPruebas
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.PenalizacionTrafico
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SolicitudParada
import bo.umsa.mikarga.domain.model.Tramo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Verifica el contrato HTTP B3 y el mapeo de DTOs del motor remoto. */
@OptIn(ExperimentalCoroutinesApi::class)
class RemoteRoutingServiceImplTest {
    private lateinit var servidor: MockWebServer
    private lateinit var servicio: RemoteRoutingServiceImpl

    @Before
    fun preparar() {
        servidor =
            MockWebServer().apply {
                start()
            }
        servicio = RemoteRoutingServiceImpl(crearApi(servidor))
    }

    @After
    fun limpiar() {
        servidor.shutdown()
    }

    @Test
    fun `optimizar consume el endpoint y conserva los datos de las paradas`() =
        runTest {
            responder(
                200,
                """
                {
                  "order": [{
                    "id": "stop-1",
                    "establishmentId": "est-1",
                    "seq": 1,
                    "distanceMeters": 1200.0,
                    "eta": "2026-11-28T12:05:00Z",
                    "status": "pending"
                  }],
                  "totalKm": 1.2,
                  "etaMinutes": 5,
                  "trafficUnavailable": true
                }
                """.trimIndent(),
            )

            val ruta = servicio.optimizar(planta, paradas)

            assertEquals(1, ruta?.paradas?.size)
            assertEquals("Tienda Norte", ruta?.paradas?.first()?.nombre)
            assertEquals("Av. Norte 1", ruta?.paradas?.first()?.direccion)
            assertEquals(1.2, ruta?.paradas?.first()?.distanciaDesdeAnteriorKm ?: 0.0, 0.0)
            assertEquals(1.2, ruta?.distanciaTotalKm ?: 0.0, 0.0)
            assertEquals(5, ruta?.etaTotalMinutos)
            assertEquals(2, ruta?.trazado?.size)

            val peticion = servidor.takeRequest()
            assertEquals("/functions/v1/routes/optimize", peticion.path)
            val cuerpo = jsonPruebas.parseToJsonElement(requireNotNull(peticion.body).readUtf8())
            assertEquals(-16.4897, cuerpo.jsonObject["plant"]!!.jsonObject.campoDouble("lat"), 0.0)
            assertEquals(
                "est-1",
                cuerpo
                    .jsonObject["stops"]!!
                    .jsonArray[0]
                    .jsonObject
                    .campo("establishmentId"),
            )
        }

    @Test
    fun `recalcular envia dos posiciones y aplica la version del backend`() =
        runTest {
            responder(
                200,
                """
                {
                  "order": [{
                    "id": "stop-1",
                    "establishmentId": "est-1",
                    "seq": 1,
                    "distanceMeters": 900.0,
                    "status": "completed"
                  }],
                  "totalKm": 0.9,
                  "etaMinutes": 4,
                  "version": 3,
                  "reason": "deviation",
                  "recalculated": true,
                  "calcMs": 12
                }
                """.trimIndent(),
            )

            val penalizacion =
                PenalizacionTrafico(
                    tramo = Tramo(posicion, Coordenada(-16.51, -68.13)),
                    minutosExtra = 15,
                )
            val resultado =
                servicio.recalcular(
                    ruta = rutaBase(),
                    posicion = posicion,
                    penalizacion = penalizacion,
                    historial = listOf(Coordenada(-16.48, -68.1)),
                    incidenciaGrave = true,
                    cargaModificada = true,
                )

            assertEquals(3, resultado?.version)
            assertEquals(EstadoParada.ENTREGADA, resultado?.paradas?.first()?.estado)
            assertEquals(0.9, resultado?.distanciaTotalKm ?: 0.0, 0.0)

            val peticion = servidor.takeRequest()
            assertEquals("/functions/v1/routes/recalculate", peticion.path)
            val cuerpo = jsonPruebas.parseToJsonElement(requireNotNull(peticion.body).readUtf8())
            assertEquals(
                "car-demo-supervision-1",
                cuerpo.jsonObject.campo("route_id"),
            )
            val posicionesEnviadas = cuerpo.jsonObject["positions"]!!.jsonArray
            assertEquals(2, posicionesEnviadas.size)
            assertEquals(
                -16.48,
                posicionesEnviadas[0].jsonObject.campoDouble("lat"),
                0.0,
            )
            assertEquals(
                -16.5,
                posicionesEnviadas[1].jsonObject.campoDouble("lat"),
                0.0,
            )
            assertEquals(
                true,
                cuerpo.jsonObject["high_severity_incident"]!!.jsonPrimitive.boolean,
            )
            assertEquals(true, cuerpo.jsonObject["load_changed"]!!.jsonPrimitive.boolean)
        }

    @Test
    fun `sin cambio relevante el motor remoto devuelve null para usar el respaldo`() =
        runTest {
            responder(200, """{"recalculated":false,"order":[],"totalKm":0,"etaMinutes":0}""")

            assertNull(servicio.recalcular(rutaBase(), posicion))
        }

    @Test
    fun `alternativas consume el endpoint de consulta del backend`() =
        runTest {
            responder(
                200,
                """
                {
                  "alternatives": [{
                    "order": [{
                      "id": "stop-1",
                      "establishmentId": "est-1",
                      "seq": 1,
                      "distanceMeters": 1100.0,
                      "status": "pending"
                    }],
                    "totalKm": 1.1,
                    "etaMinutes": 6
                  }],
                  "trafficUnavailable": true
                }
                """.trimIndent(),
            )

            val alternativa = servicio.recalcular(rutaBase(), posicion, alternativa = true)

            assertEquals(1.1, alternativa?.distanciaTotalKm ?: 0.0, 0.0)
            assertEquals("Tienda Norte", alternativa?.paradas?.first()?.nombre)

            val peticion = servidor.takeRequest()
            val url = requireNotNull(peticion.requestUrl)
            assertEquals("/functions/v1/routes/alternatives", url.encodedPath)
            assertEquals(
                "car-demo-supervision-1",
                url.queryParameter("route_id"),
            )
        }

    @Test
    fun `un error HTTP se traduce en null sin cancelar la corutina`() =
        runTest {
            responder(500, """{"error":"internal_error"}""")

            assertNull(servicio.recalcular(rutaBase(), posicion))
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

    private fun rutaBase() =
        Ruta(
            id = "rut-1",
            cargaId = "car-demo-supervision-1",
            conductorId = "uid-driver",
            planta = planta,
            paradas =
                listOf(
                    ParadaRuta(
                        id = "stop-1",
                        establecimientoId = "est-1",
                        nombre = "Tienda Norte",
                        direccion = "Av. Norte 1",
                        coordenada = Coordenada(-16.5, -68.12),
                        orden = 1,
                    ),
                ),
            distanciaTotalKm = 1.0,
            etaTotalMinutos = 5,
            trazado = listOf(planta),
            actualizadaEnEpochSegundos = 1L,
        )

    private fun JsonObject.campo(nombre: String): String = requireNotNull(this[nombre]).jsonPrimitive.content

    private fun JsonObject.campoDouble(nombre: String): Double = requireNotNull(this[nombre]).jsonPrimitive.double

    private companion object {
        val planta = Coordenada(-16.4897, -68.1193)
        val posicion = Coordenada(-16.5, -68.12)
        val paradas =
            listOf(
                SolicitudParada("est-1", "Tienda Norte", "Av. Norte 1", Coordenada(-16.5, -68.12)),
            )
    }
}
