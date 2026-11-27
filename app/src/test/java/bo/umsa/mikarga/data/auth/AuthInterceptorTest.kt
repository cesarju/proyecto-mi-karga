package bo.umsa.mikarga.data.auth

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AuthInterceptorTest {
    private lateinit var servidor: MockWebServer

    @Before
    fun setUp() {
        servidor = MockWebServer()
        servidor.start()
    }

    @After
    fun tearDown() {
        servidor.shutdown()
    }

    private fun cliente(proveedor: TokenProvider): OkHttpClient =
        OkHttpClient
            .Builder()
            .addInterceptor(AuthInterceptor(proveedor, ANON_KEY))
            .build()

    private fun request(): Request = Request.Builder().url(servidor.url("/rest/v1/users")).build()

    @Test
    fun `agrega apikey y el token de la sesion`() {
        servidor.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
        val proveedor = ProveedorFalso(token = "token-viejo")

        val respuesta = cliente(proveedor).newCall(request()).execute()

        assertEquals(200, respuesta.code)
        respuesta.close()
        val recibido = servidor.takeRequest()
        assertEquals("Bearer token-viejo", recibido.getHeader("Authorization"))
        assertEquals(ANON_KEY, recibido.getHeader("apikey"))
    }

    @Test
    fun `sin sesion usa la clave anonima`() {
        servidor.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
        val proveedor = ProveedorFalso(token = null)

        val respuesta = cliente(proveedor).newCall(request()).execute()

        assertEquals(200, respuesta.code)
        respuesta.close()
        assertEquals("Bearer $ANON_KEY", servidor.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `ante un 401 refresca y reintenta una vez`() {
        servidor.enqueue(MockResponse().setResponseCode(401))
        servidor.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
        val proveedor = ProveedorFalso(token = "token-viejo", refresco = "token-nuevo")

        val respuesta = cliente(proveedor).newCall(request()).execute()

        assertEquals(200, respuesta.code)
        respuesta.close()
        assertEquals("Bearer token-viejo", servidor.takeRequest().getHeader("Authorization"))
        assertEquals("Bearer token-nuevo", servidor.takeRequest().getHeader("Authorization"))
        assertFalse(proveedor.notificado)
    }

    @Test
    fun `si el refresco falla cierra la sesion`() {
        servidor.enqueue(MockResponse().setResponseCode(401))
        val proveedor = ProveedorFalso(token = "token-viejo", refresco = null)

        val respuesta = cliente(proveedor).newCall(request()).execute()

        assertEquals(401, respuesta.code)
        respuesta.close()
        assertTrue(proveedor.notificado)
        assertEquals(1, servidor.requestCount)
    }

    @Test
    fun `respeta un Authorization explicito del repositorio`() {
        servidor.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
        val proveedor = ProveedorFalso(token = "token-viejo")
        val solicitud =
            Request
                .Builder()
                .url(servidor.url("/rest/v1/users"))
                .header("Authorization", "Bearer token-de-perfil")
                .build()

        val respuesta = cliente(proveedor).newCall(solicitud).execute()

        assertEquals(200, respuesta.code)
        respuesta.close()
        assertEquals("Bearer token-de-perfil", servidor.takeRequest().getHeader("Authorization"))
    }

    private class ProveedorFalso(
        private val token: String?,
        private val refresco: String? = null,
    ) : TokenProvider {
        var notificado: Boolean = false

        override fun tokenActual(): String? = token

        override fun refrescarBloqueante(): String? = refresco

        override fun notificarNoAutorizado() {
            notificado = true
        }
    }

    private companion object {
        const val ANON_KEY = "anon-key"
    }
}
