package bo.umsa.mikarga.data.auth

import android.content.SharedPreferences
import bo.umsa.mikarga.Fixtures
import bo.umsa.mikarga.data.remote.firebase.FirebaseAuthApi
import bo.umsa.mikarga.data.remote.firebase.FirebaseLoginRequest
import bo.umsa.mikarga.data.remote.firebase.FirebaseLoginResponse
import bo.umsa.mikarga.data.remote.firebase.FirebaseOobRequest
import bo.umsa.mikarga.data.remote.firebase.FirebaseOobResponse
import bo.umsa.mikarga.data.remote.firebase.FirebaseRefreshRequest
import bo.umsa.mikarga.data.remote.firebase.FirebaseRefreshResponse
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Sesion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** Cubre el datasource REST de Firebase, el proveedor de tokens y la sesion cifrada. */
class AuthDatosTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val api = mockk<FirebaseAuthApi>(relaxed = true)
    private val firebase = FirebaseAuthDataSource(api, json, "clave-prueba")

    @Test
    fun `iniciar sesion normaliza respuesta y expiracion`() =
        runTest {
            val clave = slot<String>()
            val cuerpo = slot<bo.umsa.mikarga.data.remote.firebase.FirebaseLoginRequest>()
            coEvery { api.iniciarSesion(capture(clave), capture(cuerpo)) } returns
                FirebaseLoginResponse(
                    idToken = "id-token",
                    refreshToken = "refresh-token",
                    expiresIn = "3600",
                    localId = "uid-1",
                    email = "correo@mikarga.bo",
                )

            val sesion = firebase.iniciarSesion("USER@MIKARGA.BO", "clave")

            assertEquals("uid-1", sesion.uid)
            assertEquals("correo@mikarga.bo", sesion.email)
            assertEquals("id-token", sesion.idToken)
            assertEquals("refresh-token", sesion.refreshToken)
            assertTrue(sesion.expiraEnEpochSegundos > System.currentTimeMillis() / 1000)
            assertEquals("clave-prueba", clave.captured)
            assertEquals("USER@MIKARGA.BO", cuerpo.captured.email)
            assertEquals("clave", cuerpo.captured.password)
            assertTrue(cuerpo.captured.returnSecureToken)
        }

    @Test
    fun `iniciar sesion usa el correo enviado si Firebase no lo devuelve`() =
        runTest {
            coEvery { api.iniciarSesion(any(), any()) } returns
                FirebaseLoginResponse(idToken = "id", refreshToken = "refresh", expiresIn = "7200", localId = "uid")

            val sesion = firebase.iniciarSesion("jquispe@mikarga.bo", "clave")

            val ahora = System.currentTimeMillis() / 1000
            val rango = (7200L + ahora - 5_000L)..(7200L + ahora + 5_000L)
            assertEquals("jquispe@mikarga.bo", sesion.email)
            assertEquals("refresh", sesion.refreshToken)
            assertTrue(sesion.expiraEnEpochSegundos in rango)
        }

    @Test
    fun `iniciar sesion traduce credenciales y cuenta deshabilitada`() =
        runTest {
            coEvery { api.iniciarSesion(any(), any()) } throws httpError(400, "EMAIL_NOT_FOUND")
            val credenciales = errorDe { firebase.iniciarSesion("a@b.bo", "x") }
            assertEquals(CodigoError.CREDENCIALES, credenciales.codigo)

            coEvery { api.iniciarSesion(any(), any()) } throws httpError(400, "USER_DISABLED")
            val inactiva = errorDe { firebase.iniciarSesion("a@b.bo", "x") }
            assertEquals(CodigoError.USUARIO_INACTIVO, inactiva.codigo)

            coEvery { api.iniciarSesion(any(), any()) } throws httpError(400, "TOO_MANY_ATTEMPTS_TRY_LATER")
            val intentos = errorDe { firebase.iniciarSesion("a@b.bo", "x") }
            assertEquals(CodigoError.SERVIDOR, intentos.codigo)

            coEvery { api.iniciarSesion(any(), any()) } throws httpError(500, "INTERNAL")
            assertEquals(CodigoError.SERVIDOR, errorDe { firebase.iniciarSesion("a@b.bo", "x") }.codigo)

            coEvery { api.iniciarSesion(any(), any()) } throws httpError(400, "cuerpo-que-no-es-json")
            assertEquals(CodigoError.SERVIDOR, errorDe { firebase.iniciarSesion("a@b.bo", "x") }.codigo)
        }

    @Test
    fun `iniciar sesion detecta respuesta incompleta y error de red`() =
        runTest {
            coEvery { api.iniciarSesion(any(), any()) } returns FirebaseLoginResponse(localId = "uid-1")
            assertEquals(CodigoError.SERVIDOR, errorDe { firebase.iniciarSesion("a@b.bo", "x") }.codigo)

            coEvery { api.iniciarSesion(any(), any()) } throws IOException("sin red")
            assertEquals(CodigoError.RED, errorDe { firebase.iniciarSesion("a@b.bo", "x") }.codigo)
        }

    @Test
    fun `refrescar conserva el refresh token ausente y traduce errores`() =
        runTest {
            val url = slot<String>()
            coEvery { api.refrescar(capture(url), any()) } returns
                FirebaseRefreshResponse(idToken = "id-nuevo", expiresIn = "3600", userId = "uid-1")

            val renovada = firebase.refrescar("refresh-viejo")

            assertEquals("refresh-viejo", renovada.refreshToken)
            assertEquals("id-nuevo", renovada.idToken)
            assertTrue(url.captured.contains("key=clave-prueba"))

            coEvery { api.refrescar(any(), any()) } returns FirebaseRefreshResponse(userId = "uid")
            assertEquals(CodigoError.SESION_EXPIRADA, errorDe { firebase.refrescar("r") }.codigo)

            coEvery { api.refrescar(any(), any()) } throws httpError(401, "TOKEN_EXPIRED")
            assertEquals(CodigoError.SESION_EXPIRADA, errorDe { firebase.refrescar("r") }.codigo)

            coEvery { api.refrescar(any(), any()) } throws IOException("sin red")
            assertEquals(CodigoError.RED, errorDe { firebase.refrescar("r") }.codigo)
        }

    @Test
    fun `recuperacion ignora correo inexistente y traduce los demas errores`() =
        runTest {
            coEvery { api.enviarRecuperacion(any(), any()) } returns FirebaseOobResponse(email = "a@b.bo")
            firebase.enviarRecuperacion("a@b.bo")
            coVerify(exactly = 1) { api.enviarRecuperacion("clave-prueba", any()) }

            coEvery { api.enviarRecuperacion(any(), any()) } throws httpError(400, "EMAIL_NOT_FOUND")
            firebase.enviarRecuperacion("a@b.bo")

            coEvery { api.enviarRecuperacion(any(), any()) } throws httpError(400, "INVALID_EMAIL")
            assertEquals(CodigoError.SERVIDOR, errorDe { firebase.enviarRecuperacion("a@b.bo") }.codigo)

            coEvery { api.enviarRecuperacion(any(), any()) } throws IOException("sin red")
            assertEquals(CodigoError.RED, errorDe { firebase.enviarRecuperacion("a@b.bo") }.codigo)
        }

    @Test
    fun `sin clave de Firebase falla con error de servidor`() =
        runTest {
            val sinClave = FirebaseAuthDataSource(api, json, "")

            assertEquals(CodigoError.SERVIDOR, errorDe { sinClave.iniciarSesion("a@b.bo", "x") }.codigo)
            coVerify(exactly = 0) { api.iniciarSesion(any(), any()) }
        }

    @Test
    fun `el proveedor de tokens renueva, limpia y responde en modo bloqueante`() =
        runTest {
            val store = AlmacenMemoria()
            val firebaseMock = mockk<FirebaseAuthDataSource>(relaxed = true)
            val proveedor = SessionTokenProvider(store, firebaseMock)
            val guardada = Fixtures.sesion().copy(refreshToken = "refresh-viejo", idToken = "id-viejo")
            store.guardar(guardada)

            assertEquals("id-viejo", proveedor.tokenActual())

            coEvery { firebaseMock.refrescar("refresh-viejo") } returns
                FirebaseSesion("uid", "", "id-nuevo", "refresh-nuevo", 9_000L)
            val renovada = proveedor.refrescarSesion()
            assertEquals("id-nuevo", renovada?.idToken)
            assertEquals("refresh-nuevo", store.leer()?.refreshToken)
            coEvery { firebaseMock.refrescar("refresh-nuevo") } returns
                FirebaseSesion("uid", "", "id-bloqueante", "refresh-nuevo", 9_000L)
            assertEquals("id-bloqueante", proveedor.refrescarBloqueante())

            coEvery { firebaseMock.refrescar("refresh-nuevo") } throws ErrorDominio(CodigoError.SESION_EXPIRADA, "expirada")
            assertNull(proveedor.refrescarSesion())
            assertNull(store.leer())

            store.guardar(guardada)
            coEvery { firebaseMock.refrescar("refresh-viejo") } throws ErrorDominio(CodigoError.RED, "sin red")
            assertNull(proveedor.refrescarSesion())
            assertEquals("id-viejo", store.leer()?.idToken)
            proveedor.notificarNoAutorizado()
            assertNull(store.leer())
            coVerify(atLeast = 1) { firebaseMock.refrescar(any()) }
        }

    @Test
    fun `el proveedor sin sesion guardada no refresca`() =
        runTest {
            val store = mockk<SessionStore>(relaxed = true)
            every { store.leer() } returns null
            val firebaseMock = mockk<FirebaseAuthDataSource>(relaxed = true)
            val proveedor = SessionTokenProvider(store, firebaseMock)

            assertNull(proveedor.refrescarSesion())

            verify(exactly = 0) { store.guardar(any()) }
        }

    @Test
    fun `el almacen cifrado guarda, lee una vez y limpia la sesion`() {
        val store = EncryptedSessionStore(PreferenciasMemoria(), json)
        val sesion = Fixtures.sesion()

        assertNull(store.leer())
        store.guardar(sesion)
        assertEquals(sesion, store.leer())
        assertEquals(sesion, store.sesion.value)
        store.limpiar()
        assertNull(store.leer())
        assertNull(store.sesion.value)
    }

    @Test
    fun `el almacen cifrado descarta un json corrupto`() {
        val preferencias = PreferenciasMemoria()
        preferencias.edit().putString("sesion", "{no-es-json").apply()
        val store = EncryptedSessionStore(preferencias, json)

        assertNull(store.leer())
    }

    @Test
    fun `las peticiones Firebase incluyen los campos por defecto`() {
        val login = json.encodeToString(FirebaseLoginRequest("a@b.bo", "clave"))
        assertTrue(login.contains("\"returnSecureToken\":true"))

        val recuperacion = json.encodeToString(FirebaseOobRequest(email = "a@b.bo"))
        assertTrue(recuperacion.contains("\"requestType\":\"PASSWORD_RESET\""))

        val refresco = json.encodeToString(FirebaseRefreshRequest(refreshToken = "token"))
        assertTrue(refresco.contains("\"grant_type\":\"refresh_token\""))
    }

    private fun error(mensaje: String) = """{"error":{"code":400,"message":"$mensaje","status":"INVALID_ARGUMENT"}}"""

    private fun httpError(
        codigo: Int,
        mensaje: String,
    ): HttpException {
        val cuerpo = error(mensaje).toResponseBody("application/json".toMediaType())
        return HttpException(Response.error<Any>(codigo, cuerpo))
    }

    private suspend fun errorDe(accion: suspend () -> Unit): ErrorDominio {
        val fallo = runCatching { accion() }.exceptionOrNull()
        check(fallo is ErrorDominio) { "Se esperaba ErrorDominio but was $fallo" }
        return fallo
    }

    private class AlmacenMemoria : SessionStore {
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

    private class PreferenciasMemoria : SharedPreferences {
        private val datos = mutableMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = HashMap(datos)

        override fun getString(
            key: String?,
            defValue: String?,
        ): String? = datos[key] as? String ?: defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(
            key: String?,
            defValues: MutableSet<String>?,
        ): MutableSet<String>? = datos[key] as? MutableSet<String> ?: defValues

        override fun getInt(
            key: String?,
            defValue: Int,
        ): Int = datos[key] as? Int ?: defValue

        override fun getLong(
            key: String?,
            defValue: Long,
        ): Long = datos[key] as? Long ?: defValue

        override fun getFloat(
            key: String?,
            defValue: Float,
        ): Float = datos[key] as? Float ?: defValue

        override fun getBoolean(
            key: String?,
            defValue: Boolean,
        ): Boolean = datos[key] as? Boolean ?: defValue

        override fun contains(key: String?): Boolean = datos.containsKey(key)

        override fun edit(): SharedPreferences.Editor = Editor(datos)

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

        private class Editor(
            private val datos: MutableMap<String, Any?>,
        ) : SharedPreferences.Editor {
            override fun putString(
                key: String?,
                value: String?,
            ): SharedPreferences.Editor = apply { datos[key as String] = value }

            override fun putStringSet(
                key: String?,
                values: MutableSet<String>?,
            ): SharedPreferences.Editor = apply { datos[key as String] = values }

            override fun putInt(
                key: String?,
                value: Int,
            ): SharedPreferences.Editor = apply { datos[key as String] = value }

            override fun putLong(
                key: String?,
                value: Long,
            ): SharedPreferences.Editor = apply { datos[key as String] = value }

            override fun putFloat(
                key: String?,
                value: Float,
            ): SharedPreferences.Editor = apply { datos[key as String] = value }

            override fun putBoolean(
                key: String?,
                value: Boolean,
            ): SharedPreferences.Editor = apply { datos[key as String] = value }

            override fun remove(key: String?): SharedPreferences.Editor = apply { datos.remove(key) }

            override fun clear(): SharedPreferences.Editor = apply { datos.clear() }

            override fun commit(): Boolean = true

            override fun apply() = Unit
        }
    }
}
