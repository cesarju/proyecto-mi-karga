package bo.umsa.mikarga.data.auth

import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

/**
 * Agrega `apikey` y el Firebase ID token a las peticiones a Supabase.
 * Ante un 401 intenta refrescar el token una vez; si falla, invalida la sesion
 * para que la navegacion vuelva al login.
 */
class AuthInterceptor(
    private val tokenProvider: TokenProvider,
    private val anonKey: String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = tokenProvider.tokenActual()
        val response = chain.proceed(conCredenciales(original, token ?: anonKey, forzar = false))

        if (response.code != 401 || token == null) {
            return response
        }
        // Un Authorization explicito lo gestiona el repositorio (p. ej. perfil
        // durante el login); el interceptor no debe reemplazarlo.
        if (original.header("Authorization") != null) {
            return response
        }

        response.close()
        val renovado = tokenProvider.refrescarBloqueante()
        if (renovado == null) {
            tokenProvider.notificarNoAutorizado()
            return respuestaNoAutorizada(original)
        }

        val reintento = chain.proceed(conCredenciales(original, renovado, forzar = true))
        if (reintento.code == 401) {
            tokenProvider.notificarNoAutorizado()
        }
        return reintento
    }

    private fun conCredenciales(
        request: Request,
        token: String,
        forzar: Boolean,
    ): Request {
        val builder = request.newBuilder().header("apikey", anonKey)
        if (forzar || request.header("Authorization") == null) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder.build()
    }

    private fun respuestaNoAutorizada(request: Request): Response =
        Response
            .Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .body("".toResponseBody(null))
            .build()
}
