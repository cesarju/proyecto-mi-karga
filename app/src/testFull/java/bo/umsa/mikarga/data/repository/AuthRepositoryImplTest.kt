package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.auth.FirebaseAuthDataSource
import bo.umsa.mikarga.data.auth.FirebaseSesion
import bo.umsa.mikarga.data.auth.SessionStore
import bo.umsa.mikarga.data.auth.SessionTokenProvider
import bo.umsa.mikarga.data.local.MiKargaDatabase
import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.model.Usuario
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

class AuthRepositoryImplTest {
    private lateinit var servidor: MockWebServer
    private lateinit var repositorio: AuthRepositoryImpl
    private lateinit var almacen: AlmacenSesionMemoria
    private val firebase = mockk<FirebaseAuthDataSource>(relaxed = true)
    private val proveedorToken = mockk<SessionTokenProvider>(relaxed = true)
    private val baseDatos = mockk<MiKargaDatabase>(relaxed = true)

    @Before
    fun configurar() {
        servidor = MockWebServer()
        servidor.start()
        val json = Json { ignoreUnknownKeys = true }
        val api =
            Retrofit
                .Builder()
                .baseUrl(servidor.url("/").toString())
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(MiKargaApi::class.java)
        almacen = AlmacenSesionMemoria()
        repositorio = AuthRepositoryImpl(firebase, api, almacen, proveedorToken, baseDatos)
    }

    @After
    fun cerrar() {
        servidor.shutdown()
    }

    @Test
    fun `inicia sesion con correo y lee el perfil desde Supabase`() =
        runTest {
            coEvery { firebase.iniciarSesion("admin@mikarga.bo", "clave") } returns
                sesionFirebase(
                    "uid_admin_001",
                )
            servidor.enqueue(MockResponse().setResponseCode(200).setBody(perfilAdmin(activo = true)))

            val sesion = repositorio.iniciarSesion("admin@mikarga.bo", "clave")

            assertEquals("uid_admin_001", sesion.usuario.id)
            assertEquals(Rol.ADMIN, sesion.usuario.rol)
            assertEquals(sesion, almacen.leer())
            val peticion = servidor.takeRequest()
            assertEquals("/rest/v1/users", peticion.path?.substringBefore("?"))
            assertEquals("Bearer id-token", peticion.getHeader("Authorization"))
            coVerify(exactly = 1) { firebase.iniciarSesion("admin@mikarga.bo", "clave") }
        }

    @Test
    fun `inicia sesion con nombre de usuario resuelto por la edge function`() =
        runTest {
            coEvery { firebase.iniciarSesion("juan.quispe@mikarga.bo", "clave") } returns
                sesionFirebase(
                    "uid_driver_001",
                )
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("{\"email\":\"juan.quispe@mikarga.bo\"}"))
            servidor.enqueue(MockResponse().setResponseCode(200).setBody(perfilConductor(activo = true)))

            val sesion = repositorio.iniciarSesion("jquispe", "clave")

            assertEquals("uid_driver_001", sesion.usuario.id)
            val resolucion = servidor.takeRequest()
            assertEquals("/functions/v1/resolve-username", resolucion.path)
            assertEquals("{\"username\":\"jquispe\"}", resolucion.body.readUtf8())
            servidor.takeRequest()
            coVerify(exactly = 1) { firebase.iniciarSesion("juan.quispe@mikarga.bo", "clave") }
        }

    @Test
    fun `rechaza el login cuando el perfil esta inactivo`() =
        runTest {
            coEvery { firebase.iniciarSesion("juan.quispe@mikarga.bo", "clave") } returns
                sesionFirebase(
                    "uid_driver_001",
                )
            servidor.enqueue(MockResponse().setResponseCode(200).setBody(perfilConductor(activo = false)))

            assertErrorDominio(CodigoError.USUARIO_INACTIVO) {
                repositorio.iniciarSesion("juan.quispe@mikarga.bo", "clave")
            }

            assertNull(almacen.leer())
        }

    @Test
    fun `envia la recuperacion de contrasena a Firebase`() =
        runTest {
            coEvery { firebase.enviarRecuperacion(any()) } returns Unit

            repositorio.enviarRecuperacion("admin@mikarga.bo")

            coVerify(exactly = 1) { firebase.enviarRecuperacion("admin@mikarga.bo") }
        }

    @Test
    fun `cierra la sesion y limpia la base local`() =
        runTest {
            almacen.guardar(sesionGuardada(activo = true))

            repositorio.cerrarSesion()

            assertNull(almacen.leer())
            verify(exactly = 1) { baseDatos.clearAllTables() }
        }

    @Test
    fun `rechaza una sesion guardada de usuario inactivo sin consultar la red`() =
        runTest {
            almacen.guardar(sesionGuardada(activo = false))

            assertErrorDominio(CodigoError.USUARIO_INACTIVO) { repositorio.restaurarSesion() }

            assertNull(almacen.leer())
            assertEquals(0, servidor.requestCount)
        }

    private suspend fun assertErrorDominio(
        codigo: CodigoError,
        bloque: suspend () -> Unit,
    ): ErrorDominio {
        try {
            bloque()
        } catch (error: ErrorDominio) {
            assertEquals(codigo, error.codigo)
            return error
        }
        org.junit.Assert.fail("Se esperaba ErrorDominio con codigo $codigo")
        throw IllegalStateException("Codigo inalcanzable")
    }

    private fun sesionFirebase(uid: String) =
        FirebaseSesion(
            uid = uid,
            email = "correo@mikarga.bo",
            idToken = "id-token",
            refreshToken = "refresh-token",
            expiraEnEpochSegundos = (System.currentTimeMillis() / 1000) + 3600,
        )

    private fun sesionGuardada(activo: Boolean) =
        Sesion(
            uid = "uid_driver_001",
            idToken = "id-token-vigente",
            refreshToken = "refresh-token",
            expiraEnEpochSegundos = (System.currentTimeMillis() / 1000) + 3600,
            usuario =
                Usuario(
                    id = "uid_driver_001",
                    nombre = "Juan Quispe",
                    username = "jquispe",
                    email = "juan.quispe@mikarga.bo",
                    rol = Rol.DRIVER,
                    activo = activo,
                ),
        )

    private fun perfilAdmin(activo: Boolean) =
        """
        [{"id":"uid_admin_001","name":"Administrador MiKarga","username":"admin",
          "email":"admin@mikarga.bo","role":"admin","store_id":null,"active":$activo}]
        """.trimIndent()

    private fun perfilConductor(activo: Boolean) =
        """
        [{"id":"uid_driver_001","name":"Juan Quispe","username":"jquispe",
          "email":"juan.quispe@mikarga.bo","role":"driver","store_id":null,"active":$activo}]
        """.trimIndent()

    private class AlmacenSesionMemoria : SessionStore {
        private val estado = MutableStateFlow<Sesion?>(null)
        override val sesion: StateFlow<Sesion?> = estado

        override fun leer(): Sesion? = estado.value

        override fun guardar(sesion: Sesion) {
            estado.value = sesion
        }

        override fun limpiar() {
            estado.value = null
        }
    }
}
