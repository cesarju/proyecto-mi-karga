package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.local.B2CacheStore
import bo.umsa.mikarga.domain.model.CategoriaProducto
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Establecimiento
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.Producto
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.model.TipoEstablecimiento
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.domain.model.Vehiculo
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Escrituras PostgREST, reflejo en cache y traduccion de errores de los catalogos B2. */
class CatalogosB2EscrituraTest {
    private lateinit var servidor: MockWebServer
    private lateinit var cache: B2CacheDaoMemoria
    private lateinit var productos: ProductoRepositoryImpl
    private lateinit var establecimientos: EstablecimientoRepositoryImpl
    private lateinit var sesion: SesionMemoria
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
        sesion = SesionMemoria()
        sesion.guardar(sesionDe(Rol.LOGISTICS))
        vehiculos = VehiculoRepositoryImpl(api, store, sesion, jsonPruebas)
    }

    @After
    fun cerrar() {
        servidor.shutdown()
    }

    @Test
    fun `producto crea actualiza activa y conserva el ultimo estado en cache`() =
        runTest {
            servidor.enqueue(respuesta(PRODUCTO_CREADO))
            servidor.enqueue(respuesta(PRODUCTO_ACTUALIZADO))
            servidor.enqueue(respuesta(PRODUCTO_ACTIVADO))

            val creado = productos.crear(producto())
            assertEquals("Leche entera", creado.nombre)
            assertEquals(CategoriaProducto.LECHE, creado.categoria)

            val actualizado = productos.actualizar(producto().copy(nombre = "Leche actualizada"))
            assertEquals("Leche actualizada", actualizado.nombre)

            val activado = productos.cambiarActivo("prod-1", false)
            assertTrue(!activado.activo)

            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
            val guardados = productos.listar()
            assertEquals(1, guardados.size)
            assertEquals("Leche actualizada", guardados.first().nombre)
            assertTrue(!guardados.first().activo)
            assertEquals("POST", servidor.takeRequest().method)
            assertEquals("PATCH", servidor.takeRequest().method)
            assertEquals("PATCH", servidor.takeRequest().method)
        }

    @Test
    fun `producto traduce respuestas vacias malformadas y de red`() =
        runTest {
            servidor.enqueue(respuesta("[]"))
            assertEquals(CodigoError.SERVIDOR, errorDe { productos.crear(producto()) }.codigo)

            servidor.enqueue(respuesta("{no-es-json"))
            assertEquals(CodigoError.SERVIDOR, errorDe { productos.actualizar(producto()) }.codigo)

            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
            assertEquals(CodigoError.SERVIDOR, errorDe { productos.cambiarActivo("prod-1", true) }.codigo)

            servidor.enqueue(MockResponse().setResponseCode(401).setBody("{}"))
            assertEquals(CodigoError.SESION_EXPIRADA, errorDe { productos.crear(producto()) }.codigo)

            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
            assertEquals(CodigoError.SERVIDOR, errorDe { productos.listar() }.codigo)

            servidor.enqueue(respuesta("{no-es-json"))
            assertEquals(CodigoError.SERVIDOR, errorDe { productos.listar() }.codigo)
        }

    @Test
    fun `establecimiento crea actualiza activa y reemplaza en cache`() =
        runTest {
            servidor.enqueue(respuesta(ESTABLECIMIENTO_CREADO))
            servidor.enqueue(respuesta(ESTABLECIMIENTO_ACTUALIZADO))
            servidor.enqueue(respuesta(ESTABLECIMIENTO_ACTIVADO))

            val creado = establecimientos.crear(establecimiento())
            assertEquals(TipoEstablecimiento.TIENDA, creado.tipo)

            val actualizado =
                establecimientos.actualizar(establecimiento().copy(nombre = "Tienda actualizada"))
            assertEquals("Tienda actualizada", actualizado.nombre)

            val activado = establecimientos.cambiarActivo("store-1", false)
            assertTrue(!activado.activo)

            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
            val guardados = establecimientos.listar()
            assertEquals(1, guardados.size)
            assertEquals("Tienda actualizada", guardados.first().nombre)
            assertTrue(!guardados.first().activo)
        }

    @Test
    fun `establecimiento traduce errores de escritura y cache sin datos`() =
        runTest {
            servidor.enqueue(respuesta("[]"))
            assertEquals(CodigoError.SERVIDOR, errorDe { establecimientos.crear(establecimiento()) }.codigo)

            servidor.enqueue(respuesta("{no-es-json"))
            assertEquals(CodigoError.SERVIDOR, errorDe { establecimientos.actualizar(establecimiento()) }.codigo)

            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
            assertEquals(CodigoError.SERVIDOR, errorDe { establecimientos.cambiarActivo("store-1", true) }.codigo)

            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
            assertEquals(CodigoError.SERVIDOR, errorDe { establecimientos.listar() }.codigo)
        }

    @Test
    fun `vehiculo crea y actualiza segun el rol y cambia estado por rpc`() =
        runTest {
            servidor.enqueue(respuesta(VEHICULO_CREADO))
            val creado = vehiculos.crear(vehiculo())
            assertEquals("1234-ABC", creado.placa)

            sesion.guardar(sesionDe(Rol.ADMIN))
            servidor.enqueue(respuesta(VEHICULO_EDITADO))
            servidor.enqueue(respuesta(VEHICULO_ASIGNADO))
            val editado =
                vehiculos.actualizar(
                    vehiculo().copy(modelo = "Nuevo modelo", estado = EstadoVehiculo.ASIGNADO),
                )
            assertEquals("Nuevo modelo", editado.modelo)
            assertEquals(EstadoVehiculo.ASIGNADO, editado.estado)

            sesion.guardar(sesionDe(Rol.LOGISTICS))
            servidor.enqueue(respuesta(VEHICULO_ASIGNADO))
            val asignado = vehiculos.actualizar(vehiculo())
            assertEquals(EstadoVehiculo.ASIGNADO, asignado.estado)

            servidor.enqueue(respuesta(VEHICULO_DISPONIBLE))
            val disponible = vehiculos.cambiarEstado("veh-1", EstadoVehiculo.DISPONIBLE)
            assertEquals(EstadoVehiculo.DISPONIBLE, disponible.estado)

            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
            assertEquals(1, vehiculos.listar().size)
        }

    @Test
    fun `vehiculo traduce errores de rpc cache y respuesta invalida`() =
        runTest {
            servidor.enqueue(respuesta("[]"))
            assertEquals(CodigoError.SERVIDOR, errorDe { vehiculos.crear(vehiculo()) }.codigo)

            servidor.enqueue(respuesta("{no-es-json"))
            assertEquals(CodigoError.SERVIDOR, errorDe { vehiculos.cambiarEstado("veh-1", EstadoVehiculo.ASIGNADO) }.codigo)

            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
            assertEquals(CodigoError.SERVIDOR, errorDe { vehiculos.actualizar(vehiculo()) }.codigo)

            servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
            assertEquals(CodigoError.SERVIDOR, errorDe { vehiculos.listar() }.codigo)
        }

    private fun producto() =
        Producto(
            id = "prod-1",
            nombre = "Leche entera",
            categoria = CategoriaProducto.LECHE,
            unidad = "L",
            pesoKg = 1.0,
            precioBs = 8.5,
        )

    private fun establecimiento() =
        Establecimiento(
            id = "store-1",
            nombre = "Tienda Sopocachi",
            tipo = TipoEstablecimiento.TIENDA,
            direccion = "La Paz",
            latitud = -16.5,
            longitud = -68.1,
        )

    private fun vehiculo() =
        Vehiculo(
            id = "veh-1",
            placa = "1234-ABC",
            modelo = "Camion",
            capacidadKg = 1200.0,
        )

    private fun sesionDe(rol: Rol) =
        Sesion(
            uid = "uid-1",
            idToken = "token",
            refreshToken = "refresh",
            expiraEnEpochSegundos = 9_999L,
            usuario = Usuario("uid-1", "Usuario", "usuario", "usuario@mikarga.bo", rol),
        )

    private fun respuesta(cuerpo: String) = MockResponse().setResponseCode(200).setBody(cuerpo)

    private suspend fun errorDe(accion: suspend () -> Unit): ErrorDominio {
        val fallo = runCatching { accion() }.exceptionOrNull()
        check(fallo is ErrorDominio) { "Se esperaba ErrorDominio but was $fallo" }
        return fallo
    }

    private companion object {
        const val PRODUCTO_CREADO =
            """[{"id":"uuid-1","external_id":"prod-1","name":"Leche entera","category":"leche",
                "unit":"L","weight_kg":1.0,"price_bs":8.5,"active":true}]"""

        const val PRODUCTO_ACTUALIZADO =
            """[{"id":"uuid-1","external_id":"prod-1","name":"Leche actualizada","category":"leche",
                "unit":"L","weight_kg":1.0,"price_bs":8.5,"active":true}]"""

        const val PRODUCTO_ACTIVADO =
            """[{"id":"uuid-1","external_id":"prod-1","name":"Leche actualizada","category":"leche",
                "unit":"L","weight_kg":1.0,"price_bs":8.5,"active":false}]"""

        const val ESTABLECIMIENTO_CREADO =
            """[{"id":"uuid-2","external_id":"store-1","name":"Tienda Sopocachi","type":"store",
                "address":"La Paz","lat":-16.5,"lng":-68.1,"active":true}]"""

        const val ESTABLECIMIENTO_ACTUALIZADO =
            """[{"id":"uuid-2","external_id":"store-1","name":"Tienda actualizada","type":"store",
                "address":"La Paz","lat":-16.5,"lng":-68.1,"active":true}]"""

        const val ESTABLECIMIENTO_ACTIVADO =
            """[{"id":"uuid-2","external_id":"store-1","name":"Tienda actualizada","type":"store",
                "address":"La Paz","lat":-16.5,"lng":-68.1,"active":false}]"""

        const val VEHICULO_CREADO =
            """[{"id":"uuid-3","external_id":"veh-1","plate":"1234-ABC","model":"Camion",
                "capacity_kg":1200.0,"status":"available"}]"""

        const val VEHICULO_EDITADO =
            """[{"id":"uuid-3","external_id":"veh-1","plate":"1234-ABC","model":"Nuevo modelo",
                "capacity_kg":1200.0,"status":"available"}]"""

        const val VEHICULO_ASIGNADO =
            """{"id":"uuid-3","external_id":"veh-1","plate":"1234-ABC","model":"Nuevo modelo",
                "capacity_kg":1200.0,"status":"assigned"}"""

        const val VEHICULO_DISPONIBLE =
            """{"id":"uuid-3","external_id":"veh-1","plate":"1234-ABC","model":"Nuevo modelo",
                "capacity_kg":1200.0,"status":"available"}"""
    }
}
