package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.local.B2CacheStore
import bo.umsa.mikarga.domain.model.CategoriaProducto
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Establecimiento
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.TipoEstablecimiento
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Pruebas de mapeo, errores del servidor y caché de los catalogos B2. */
class CatalogosB2RepositoryImplTest {
    private lateinit var servidor: MockWebServer
    private lateinit var cache: B2CacheDaoMemoria
    private lateinit var productos: ProductoRepositoryImpl
    private lateinit var establecimientos: EstablecimientoRepositoryImpl
    private lateinit var vehiculos: VehiculoRepositoryImpl

    @Before
    fun configurar() {
        servidor = MockWebServer()
        servidor.start()
        cache = B2CacheDaoMemoria()
        val store = B2CacheStore(cache, jsonPruebas)
        val api = crearApi(servidor)
        productos = ProductoRepositoryImpl(api, store, jsonPruebas)
        establecimientos = EstablecimientoRepositoryImpl(api, store, jsonPruebas)
        vehiculos = VehiculoRepositoryImpl(api, store, SesionMemoria(), jsonPruebas)
    }

    @After
    fun cerrar() {
        servidor.shutdown()
    }

    @Test
    fun `lista productos y mapea el DTO al dominio`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("[$PRODUCTO_JSON]"))

            val resultado = productos.listar()

            assertEquals(1, resultado.size)
            assertEquals("prod-leche-001", resultado.first().id)
            assertEquals("Leche entera", resultado.first().nombre)
            assertEquals(CategoriaProducto.LECHE, resultado.first().categoria)
            assertEquals(1.0, resultado.first().pesoKg, 0.0)
            assertEquals(8.5, resultado.first().precioBs, 0.0)
            val peticion = servidor.takeRequest()
            assertEquals("/rest/v1/products", peticion.path?.substringBefore("?"))
            assertEquals(true, peticion.requestUrl?.queryParameter("select")?.contains("external_id"))
        }

    @Test
    fun `lista establecimientos y mapea el tipo`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("[$ESTABLECIMIENTO_JSON]"))

            val resultado = establecimientos.listar()

            assertEquals("store-miraflores", resultado.first().id)
            assertEquals(TipoEstablecimiento.SUPERMERCADO, resultado.first().tipo)
            assertEquals(-16.499, resultado.first().latitud, 0.0)
            assertEquals("/rest/v1/stores", servidor.takeRequest().path?.substringBefore("?"))
        }

    @Test
    fun `lista vehiculos y mapea el estado`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("[$VEHICULO_JSON]"))

            val resultado = vehiculos.listar()

            assertEquals("veh-001", resultado.first().id)
            assertEquals(EstadoVehiculo.ASIGNADO, resultado.first().estado)
            assertEquals(1200.0, resultado.first().capacidadKg, 0.0)
            assertEquals("/rest/v1/vehicles", servidor.takeRequest().path?.substringBefore("?"))
        }

    @Test
    fun `muestra el mensaje del servidor cuando falla una escritura`() =
        runTest {
            servidor.enqueue(
                MockResponse()
                    .setResponseCode(403)
                    .setBody("{\"message\":\"Solo administradores pueden escribir catalogos.\"}"),
            )

            var error: ErrorDominio? = null
            try {
                establecimientos.crear(
                    Establecimiento(
                        id = "store-nuevo",
                        nombre = "Tienda nueva",
                        tipo = TipoEstablecimiento.TIENDA,
                        direccion = "La Paz",
                        latitud = -16.5,
                        longitud = -68.1,
                    ),
                )
            } catch (e: ErrorDominio) {
                error = e
            }

            assertEquals(CodigoError.SIN_PERMISO, error?.codigo)
            assertEquals("Solo administradores pueden escribir catalogos.", error?.message)
        }

    @Test
    fun `usa el catalogo guardado cuando no hay conexion`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("[$PRODUCTO_JSON]"))
            productos.listar()
            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

            val resultado = productos.listar()

            assertEquals(1, resultado.size)
            assertEquals("prod-leche-001", resultado.first().id)
        }

    private companion object {
        const val PRODUCTO_JSON =
            """{"id":"30000000-0000-4000-8000-000000000001","external_id":"prod-leche-001",
               "name":"Leche entera","category":"leche","unit":"L","weight_kg":1.0,
               "price_bs":8.5,"active":true}"""

        const val ESTABLECIMIENTO_JSON =
            """{"id":"10000000-0000-4000-8000-000000000002","external_id":"store-miraflores",
               "name":"Supermercado Miraflores","type":"supermarket","address":"Av. Saavedra",
               "lat":-16.499,"lng":-68.117,"active":true}"""

        const val VEHICULO_JSON =
            """{"id":"40000000-0000-4000-8000-000000000001","external_id":"veh-001",
               "plate":"1234-ABC","model":"Camion","capacity_kg":1200.0,"status":"assigned"}"""
    }
}
