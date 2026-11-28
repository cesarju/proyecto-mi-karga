package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.local.B2CacheStore
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoCarga
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Pruebas de asignacion, errores y caché de la carga del conductor. */
class CargaRepositoryImplTest {
    private lateinit var servidor: MockWebServer
    private lateinit var cache: B2CacheDaoMemoria
    private lateinit var repositorio: CargaRepositoryImpl

    @Before
    fun configurar() {
        servidor = MockWebServer()
        servidor.start()
        cache = B2CacheDaoMemoria()
        val store = B2CacheStore(cache, jsonPruebas)
        repositorio = CargaRepositoryImpl(crearApi(servidor), store, jsonPruebas)
    }

    @After
    fun cerrar() {
        servidor.shutdown()
    }

    @Test
    fun `asigna la carga por rpc y hidrata pedidos e historial`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(200).setBody(CARGA_RPC_JSON))
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("[$CARGA_JSON]"))

            val resultado = repositorio.crear(carga())

            assertEquals("car-b2-001", resultado.id)
            assertEquals(EstadoCarga.ASSIGNED, resultado.estado)
            assertEquals("ped-b2-001", resultado.pedidoIds.single())
            assertEquals(2, resultado.historial.size)
            assertEquals(EstadoCarga.PREPARED, resultado.historial.first().estado)
            val peticion = servidor.takeRequest()
            assertEquals("/rest/v1/rpc/b2_load_assign", peticion.path)
            val cuerpo = peticion.body.readUtf8()
            assertEquals(true, cuerpo.contains("ped-b2-001"))
            assertEquals(true, cuerpo.contains("\"p_vehicle_id\":\"veh-001\""))
            assertEquals(true, cuerpo.contains("\"p_driver_id\":\"uid_driver_001\""))
            servidor.takeRequest()
        }

    @Test
    fun `muestra el mensaje de doble asignacion devuelto por el servidor`() =
        runTest {
            servidor.enqueue(
                MockResponse()
                    .setResponseCode(409)
                    .setBody(
                        "{\"message\":\"DOBLE_ASIGNACION: el conductor ya tiene una carga activa.\"," +
                            "\"code\":\"23505\"}",
                    ),
            )

            var error: ErrorDominio? = null
            try {
                repositorio.crear(carga())
            } catch (e: ErrorDominio) {
                error = e
            }

            assertEquals(CodigoError.VALIDACION, error?.codigo)
            assertEquals("DOBLE_ASIGNACION: el conductor ya tiene una carga activa.", error?.message)
            assertEquals(1, servidor.requestCount)
        }

    @Test
    fun `muestra el error de capacidad devuelto por la rpc`() =
        runTest {
            servidor.enqueue(
                MockResponse()
                    .setResponseCode(422)
                    .setBody("{\"message\":\"CAPACIDAD_EXCEDIDA: la carga supera la capacidad del vehiculo.\"}"),
            )

            var error: ErrorDominio? = null
            try {
                repositorio.crear(carga())
            } catch (e: ErrorDominio) {
                error = e
            }

            assertEquals(CodigoError.VALIDACION, error?.codigo)
            assertEquals("CAPACIDAD_EXCEDIDA: la carga supera la capacidad del vehiculo.", error?.message)
        }

    @Test
    fun `consulta la carga del conductor desde la cache sin conexion`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("[$CARGA_JSON]"))
            repositorio.listar()
            assertEquals(1, cache.listar(B2CacheStore.TIPO_CARGAS).size)
            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

            val resultado = repositorio.obtener("car-b2-001")

            assertEquals("car-b2-001", resultado?.id)
            assertEquals("ped-b2-001", resultado?.pedidoIds?.single())
            assertEquals(EstadoCarga.ASSIGNED, resultado?.estado)
        }

    private fun carga() =
        Carga(
            id = "car-b2-001",
            pedidoIds = listOf("ped-b2-001"),
            vehiculoId = "veh-001",
            conductorId = "uid_driver_001",
            estado = EstadoCarga.PENDING,
            creadaEnEpochSegundos = 1_793_000_000L,
        )

    private companion object {
        const val CARGA_JSON =
            """{"id":"60000000-0000-4000-8000-000000000001","external_id":"car-b2-001",
               "vehicle_id":"veh-001","driver_id":"uid_driver_001","status":"assigned",
               "created_at":"2026-11-28T11:00:00Z",
               "orders":[{"id":"50000000-0000-4000-8000-000000000001","external_id":"ped-b2-001"}],
               "load_events":[{"status":"prepared","detail":"Carga preparada","created_at":"2026-11-28T11:01:00Z"},
               {"status":"assigned","detail":"Carga asignada","created_at":"2026-11-28T11:02:00Z"}]}"""

        const val CARGA_RPC_JSON =
            """{"id":"60000000-0000-4000-8000-000000000001","external_id":"car-b2-001",
               "vehicle_id":"veh-001","driver_id":"uid_driver_001","status":"assigned",
               "created_at":"2026-11-28T11:00:00Z"}"""
    }
}
