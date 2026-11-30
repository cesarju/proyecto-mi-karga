package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.local.B2CacheStore
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.model.Usuario
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Persistencia real de rutas: lectura tras reinicio, escritura por rol y cache. */
class RutaRepositoryImplTest {
    private lateinit var servidor: MockWebServer

    @Before
    fun configurar() {
        servidor = MockWebServer()
        servidor.start()
    }

    @After
    fun cerrar() {
        servidor.shutdown()
    }

    @Test
    fun `lee la ruta persistida despues de reiniciar la app`() =
        runTest {
            servidor.enqueue(json(RUTA_REMOTA_JSON))
            servidor.enqueue(json(TRAZADO_REMOTO_JSON))
            val repositorio = repositorio(LOGISTICS)

            val ruta = repositorio.obtener(CARGA_ID)

            assertEquals("RUTA-ID", ruta?.id)
            assertEquals(CARGA_ID, ruta?.cargaId)
            assertEquals("uid-maria", ruta?.conductorId)
            assertEquals(1, ruta?.paradas?.size)
            assertEquals("PARADA-ID", ruta?.paradas?.first()?.id)
            assertEquals("TIENDA-EXTERNA", ruta?.paradas?.first()?.establecimientoId)
            assertEquals(EstadoParada.PENDIENTE, ruta?.paradas?.first()?.estado)
            assertEquals(3, ruta?.trazado?.size)
            assertTrue(
                servidor
                    .takeRequest()
                    .path
                    .orEmpty()
                    .contains("external_id=eq.$CARGA_ID"),
            )
        }

    @Test
    fun `la geometria vial se conserva en la cache sin red`() =
        runTest {
            servidor.enqueue(json(RUTA_REMOTA_JSON))
            servidor.enqueue(json(TRAZADO_REMOTO_JSON))
            val repositorio = repositorio(LOGISTICS)

            val remota = repositorio.obtener(CARGA_ID)
            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
            val cacheada = repositorio.obtener(CARGA_ID)

            assertEquals(3, remota?.trazado?.size)
            assertEquals(remota?.trazado, cacheada?.trazado)
        }

    @Test
    fun `un id local no uuid se consulta por external_id`() =
        runTest {
            servidor.enqueue(json(RUTA_REMOTA_JSON))
            servidor.enqueue(json(TRAZADO_REMOTO_JSON))
            val repositorio = repositorio(LOGISTICS)

            val ruta = repositorio.obtenerPorId("rut-local")

            assertEquals("RUTA-ID", ruta?.id)
            val rutaSolicitada = servidor.takeRequest().path.orEmpty()
            assertTrue(rutaSolicitada.contains("external_id=eq.rut-local"))
            assertFalse(
                rutaSolicitada.contains("?id=eq.") || rutaSolicitada.contains("&id=eq."),
            )
        }

    @Test
    fun `sin geometria disponible conserva el trazado base`() =
        runTest {
            servidor.enqueue(json(RUTA_REMOTA_JSON))
            servidor.enqueue(MockResponse().setResponseCode(403).setBody("{\"message\":\"denegado\"}"))
            val repositorio = repositorio(LOGISTICS)

            val ruta = repositorio.obtener(CARGA_ID)

            assertEquals(2, ruta?.trazado?.size)
        }

    @Test
    fun `usa la cache cuando no hay red`() =
        runTest {
            val repositorio = repositorio(DRIVER)
            val original = rutaDePrueba()
            repositorio.guardar(original)
            assertEquals(0, servidor.requestCount)

            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
            val leida = repositorio.obtener(original.cargaId)

            assertEquals(original.cargaId, leida?.cargaId)
            assertEquals(original.paradas.size, leida?.paradas?.size)
            assertEquals(original.paradas.first().id, leida?.paradas?.first()?.id)
        }

    @Test
    fun `logistica crea la ruta y sus paradas con identificadores reales`() =
        runTest {
            servidor.enqueue(json(CARGA_JSON))
            servidor.enqueue(json("[]"))
            servidor.enqueue(json(RUTA_CREADA_JSON))
            servidor.enqueue(json(TIENDAS_JSON))
            servidor.enqueue(json("[]"))
            servidor.enqueue(json(PARADA_CREADA_JSON))
            val repositorio = repositorio(LOGISTICS)

            val guardada = repositorio.guardar(rutaDePrueba())

            assertEquals("RUTA-ID", guardada.id)
            assertEquals("PARADA-ID", guardada.paradas.first().id)
            assertEquals(6, servidor.requestCount)
            val solicitudes =
                List(servidor.requestCount) {
                    servidor.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS)
                }
            val escrituraParada = solicitudes.last()
            assertTrue(
                "Rutas: ${solicitudes.map { it?.path }}",
                escrituraParada?.path.orEmpty().startsWith("/rest/v1/route_stops"),
            )
            assertTrue(
                escrituraParada
                    ?.body
                    ?.readUtf8()
                    .orEmpty()
                    .contains("\"store_id\":\"TIENDA-UUID\""),
            )
        }

    @Test
    fun `el conductor no escribe rutas en el servidor`() =
        runTest {
            val repositorio = repositorio(DRIVER)
            val original = rutaDePrueba()

            val devuelta = repositorio.guardar(original)

            assertEquals(original, devuelta)
            assertEquals(0, servidor.requestCount)
        }

    @Test
    fun `traduce el error de permisos del servidor`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(403).setBody("{\"message\":\"denegado\"}"))
            val repositorio = repositorio(LOGISTICS)

            val error = runCatching { repositorio.guardar(rutaDePrueba()) }.exceptionOrNull()

            check(error is ErrorDominio)
            assertEquals(CodigoError.SIN_PERMISO, error.codigo)
        }

    private fun repositorio(rol: Rol): RutaRepositoryImpl {
        val sesion = SesionMemoria()
        sesion.guardar(
            Sesion(
                uid = "uid-$rol",
                idToken = "token",
                refreshToken = "refresh",
                expiraEnEpochSegundos = 9_999_999_999L,
                usuario =
                    Usuario(
                        id = "uid-$rol",
                        nombre = rol.name,
                        username = rol.codigo,
                        email = "$rol@mikarga.bo",
                        rol = rol,
                    ),
            ),
        )
        return RutaRepositoryImpl(
            api = crearApi(servidor),
            cache = B2CacheStore(B2CacheDaoMemoria(), jsonPruebas),
            sesion = sesion,
            json = jsonPruebas,
        )
    }

    private fun rutaDePrueba() =
        Ruta(
            id = "RUTA-ID",
            cargaId = CARGA_ID,
            conductorId = "uid-maria",
            planta = Coordenada(-16.4897, -68.1193),
            paradas =
                listOf(
                    ParadaRuta(
                        id = "PARADA-ID",
                        establecimientoId = "TIENDA-EXTERNA",
                        nombre = "Tienda Sopocachi",
                        direccion = "Av. 20 de Octubre",
                        coordenada = Coordenada(-16.5085, -68.129),
                        orden = 1,
                        estado = EstadoParada.PENDIENTE,
                        etaMinutosAcumulado = 5,
                    ),
                ),
            distanciaTotalKm = 1.5,
            etaTotalMinutos = 5,
            trazado = listOf(Coordenada(-16.4897, -68.1193), Coordenada(-16.5085, -68.129)),
            actualizadaEnEpochSegundos = 1_000L,
        )

    private fun json(cuerpo: String) =
        MockResponse()
            .setHeader("Content-Type", "application/json")
            .setBody(cuerpo)

    private companion object {
        const val CARGA_ID = "car-prueba"
        val LOGISTICS = Rol.LOGISTICS
        val DRIVER = Rol.DRIVER

        const val CARGA_JSON =
            """
            [{"id":"CARGA-UUID","external_id":"car-prueba","driver_id":"uid-maria","status":"assigned"}]
            """

        const val RUTA_REMOTA_JSON =
            """
            [{
              "id":"RUTA-ID",
              "external_id":"car-prueba",
              "load_id":"CARGA-UUID",
              "status":"planned",
              "version":1,
              "total_km":1.5,
              "created_at":"2026-11-29T10:00:00Z",
              "loads":{"external_id":"car-prueba","driver_id":"uid-maria"},
              "route_stops":[{
                "id":"PARADA-ID",
                "store_id":"TIENDA-UUID",
                "seq":1,
                "eta":"2026-11-29T10:05:00Z",
                "status":"pending",
                "stores":{"external_id":"TIENDA-EXTERNA","name":"Tienda Sopocachi","address":"Av. 20 de Octubre","lat":-16.5085,"lng":-68.129}
              }]
            }]
            """

        const val TRAZADO_REMOTO_JSON =
            """
            {
              "available": true,
              "fallback": false,
              "encodedPolyline": "polilinea-vial",
              "points": [
                {"lat": -16.4897, "lng": -68.1193},
                {"lat": -16.498, "lng": -68.1225},
                {"lat": -16.5085, "lng": -68.129}
              ]
            }
            """

        const val RUTA_CREADA_JSON =
            """
            [{"id":"RUTA-ID","external_id":"car-prueba","load_id":"CARGA-UUID","status":"planned","version":1,"total_km":1.5,"created_at":"2026-11-29T10:00:00Z","loads":{"external_id":"car-prueba","driver_id":"uid-maria"},"route_stops":[]}]
            """

        const val TIENDAS_JSON =
            """
            [{"id":"TIENDA-UUID","external_id":"TIENDA-EXTERNA"}]
            """

        const val PARADA_CREADA_JSON =
            """
            [{"id":"PARADA-ID","store_id":"TIENDA-UUID","seq":1,"eta":"2026-11-29T10:05:00Z","status":"pending"}]
            """
    }
}
