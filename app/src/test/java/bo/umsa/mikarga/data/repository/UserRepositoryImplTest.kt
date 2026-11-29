package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.EditarUsuario
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.NuevoUsuario
import bo.umsa.mikarga.domain.model.Rol
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

class UserRepositoryImplTest {
    private lateinit var servidor: MockWebServer
    private lateinit var repositorio: UserRepositoryImpl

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
        repositorio = UserRepositoryImpl(api, json)
    }

    @After
    fun cerrar() {
        servidor.shutdown()
    }

    @Test
    fun `lista usuarios desde PostgREST sin pasar por admin-users`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("[$USUARIO_JSON]"))

            val usuarios = repositorio.listarUsuarios()

            assertEquals(1, usuarios.size)
            assertEquals("uid_driver_001", usuarios.first().id)
            assertEquals(Rol.DRIVER, usuarios.first().rol)
            val peticion = servidor.takeRequest()
            assertEquals("/rest/v1/users", peticion.path?.substringBefore("?"))
            assertEquals(
                "id,name,username,email,role,store_id,active",
                peticion.requestUrl?.queryParameter("select"),
            )
        }

    @Test
    fun `crea un usuario con la accion create y el rol correcto`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(201).setBody("{\"user\":$USUARIO_JSON}"))

            val usuario =
                repositorio.crearUsuario(
                    NuevoUsuario(
                        nombre = "Juan Quispe",
                        username = "jquispe",
                        email = "juan.quispe@mikarga.bo",
                        contrasena = "Mikarga2026!",
                        rol = Rol.DRIVER,
                    ),
                )

            assertEquals("uid_driver_001", usuario.id)
            val cuerpo = servidor.takeRequest().body.readUtf8()
            assertEquals(true, cuerpo.contains("\"action\":\"create\""))
            assertEquals(true, cuerpo.contains("\"role\":\"driver\""))
            assertEquals(true, cuerpo.contains("\"password\":\"Mikarga2026!\""))
        }

    @Test
    fun `actualiza un usuario con la accion update`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("{\"user\":$USUARIO_JSON}"))

            repositorio.actualizarUsuario(
                EditarUsuario(
                    userId = "uid_driver_001",
                    nombre = "Juan Quispe",
                    username = "jquispe",
                    email = "juan.quispe@mikarga.bo",
                    rol = Rol.LOGISTICS,
                ),
            )

            val cuerpo = servidor.takeRequest().body.readUtf8()
            assertEquals(true, cuerpo.contains("\"action\":\"update\""))
            assertEquals(true, cuerpo.contains("\"userId\":\"uid_driver_001\""))
            assertEquals(true, cuerpo.contains("\"role\":\"logistics\""))
        }

    @Test
    fun `cambia el estado del usuario con la accion setActive`() =
        runTest {
            servidor.enqueue(MockResponse().setResponseCode(200).setBody("{\"user\":$USUARIO_JSON}"))

            repositorio.cambiarEstado("uid_driver_001", activo = false)

            val cuerpo = servidor.takeRequest().body.readUtf8()
            assertEquals(true, cuerpo.contains("\"action\":\"setActive\""))
            assertEquals(true, cuerpo.contains("\"active\":false"))
        }

    @Test
    fun `lista tiendas desde PostgREST`() =
        runTest {
            servidor.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    "[{\"id\":\"10000000-0000-4000-8000-000000000001\",\"name\":\"Tienda Sopocachi\"}]",
                ),
            )

            val tiendas = repositorio.listarTiendas()

            assertEquals(1, tiendas.size)
            assertEquals("Tienda Sopocachi", tiendas.first().nombre)
            assertEquals("/rest/v1/stores", servidor.takeRequest().path?.substringBefore("?"))
        }

    @Test
    fun `traduce un 403 a error de permisos`() =
        runTest {
            servidor.enqueue(
                MockResponse()
                    .setResponseCode(403)
                    .setBody("{\"message\":\"Solo administradores\"}"),
            )

            var error: ErrorDominio? = null
            try {
                repositorio.listarUsuarios()
            } catch (e: ErrorDominio) {
                error = e
            }
            assertEquals(CodigoError.SIN_PERMISO, error?.codigo)
            assertEquals("Solo administradores", error?.message)
        }

    private companion object {
        const val USUARIO_JSON =
            """
            {"id":"uid_driver_001","name":"Juan Quispe","username":"jquispe",
             "email":"juan.quispe@mikarga.bo","role":"driver","store_id":null,"active":true}
            """
    }
}
