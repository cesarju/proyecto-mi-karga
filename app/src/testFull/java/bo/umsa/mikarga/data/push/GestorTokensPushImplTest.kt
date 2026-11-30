package bo.umsa.mikarga.data.push

import bo.umsa.mikarga.data.auth.SessionStore
import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.data.remote.dto.DeviceTokenRequestDto
import bo.umsa.mikarga.domain.model.Sesion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

/** Actualizacion del token FCM rotado sin depender de Firebase en unit tests. */
@OptIn(ExperimentalCoroutinesApi::class)
class GestorTokensPushImplTest {
    private val api = mockk<MiKargaApi>()
    private val sesion = mockk<SessionStore>()

    private fun crearGestor(uidSesion: String? = "uid-1"): GestorTokensPushImpl {
        every { sesion.leer() } returns
            if (uidSesion == null) null else mockk<Sesion>(relaxed = true) { every { uid } returns uidSesion }
        return GestorTokensPushImpl(api, sesion)
    }

    @Test
    fun `sin sesion no se registra el token rotado`() =
        runTest {
            crearGestor(uidSesion = null).registrarTokenRotado("token-nuevo")

            coVerify(exactly = 0) { api.deviceToken(any()) }
        }

    @Test
    fun `un token rotado vacio no se envia`() =
        runTest {
            crearGestor().registrarTokenRotado("   ")

            coVerify(exactly = 0) { api.deviceToken(any()) }
        }

    @Test
    fun `un token rotado valido se envia con accion register`() =
        runTest {
            coEvery { api.deviceToken(any()) } returns Response.success(JsonObject(emptyMap()))
            val peticion = slot<DeviceTokenRequestDto>()

            crearGestor().registrarTokenRotado("token-nuevo")

            coVerify { api.deviceToken(capture(peticion)) }
            assertEquals("token-nuevo", peticion.captured.token)
            assertEquals("register", peticion.captured.action)
        }

    @Test
    fun `un fallo al registrar el token rotado se propaga`() =
        runTest {
            val respuesta =
                Response.error<JsonObject>(
                    500,
                    "fallo".toResponseBody("application/json".toMediaType()),
                )
            coEvery { api.deviceToken(any()) } returns respuesta

            val error =
                runCatching { crearGestor().registrarTokenRotado("token-nuevo") }.exceptionOrNull()

            assertTrue(error?.message.orEmpty().contains("HTTP 500"))
        }
}
