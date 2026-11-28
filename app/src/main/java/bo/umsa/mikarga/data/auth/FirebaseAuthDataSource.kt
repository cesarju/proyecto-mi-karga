package bo.umsa.mikarga.data.auth

import bo.umsa.mikarga.BuildConfig
import bo.umsa.mikarga.core.AppConstants
import bo.umsa.mikarga.data.remote.firebase.FirebaseAuthApi
import bo.umsa.mikarga.data.remote.firebase.FirebaseErrorResponse
import bo.umsa.mikarga.data.remote.firebase.FirebaseLoginRequest
import bo.umsa.mikarga.data.remote.firebase.FirebaseOobRequest
import bo.umsa.mikarga.data.remote.firebase.FirebaseRefreshRequest
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Resultado normalizado del login/refresh de Firebase. */
data class FirebaseSesion(
    val uid: String,
    val email: String,
    val idToken: String,
    val refreshToken: String,
    val expiraEnEpochSegundos: Long,
)

/**
 * Acceso a Firebase Auth por REST. Se evita el SDK para no depender de
 * google-services.json y mantener el mismo stack Retrofit/OkHttp.
 */
@Singleton
class FirebaseAuthDataSource
    @Inject
    constructor(
        private val api: FirebaseAuthApi,
        private val json: Json,
    ) {
        // Costura de prueba: permite inyectar una clave sin depender de
        // BuildConfig/local.properties en las pruebas unitarias.
        private var clavePrueba: String? = null

        internal constructor(
            api: FirebaseAuthApi,
            json: Json,
            clavePrueba: String,
        ) : this(api, json) {
            this.clavePrueba = clavePrueba
        }

        @Suppress("ThrowsCount") // Mapea por separado errores HTTP, de red y respuestas incompletas.
        suspend fun iniciarSesion(
            email: String,
            contrasena: String,
        ): FirebaseSesion {
            val apiKey = requireApiKey()
            val respuesta =
                try {
                    api.iniciarSesion(
                        apiKey = apiKey,
                        request = FirebaseLoginRequest(email = email, password = contrasena),
                    )
                } catch (e: HttpException) {
                    throw mapearErrorLogin(e)
                } catch (e: IOException) {
                    throw ErrorDominio(CodigoError.RED, "Sin conexion. Revisa tu red e intenta nuevamente.", e)
                }

            val idToken = respuesta.idToken
            val refreshToken = respuesta.refreshToken
            val uid = respuesta.localId
            if (idToken.isNullOrBlank() || refreshToken.isNullOrBlank() || uid.isNullOrBlank()) {
                throw ErrorDominio(CodigoError.SERVIDOR, "Firebase devolvio una respuesta invalida.")
            }
            return FirebaseSesion(
                uid = uid,
                email = respuesta.email ?: email,
                idToken = idToken,
                refreshToken = refreshToken,
                expiraEnEpochSegundos = expiraEn(respuesta.expiresIn),
            )
        }

        @Suppress("ThrowsCount") // Un token viejo puede fallar por HTTP, red o respuesta incompleta.
        suspend fun refrescar(refreshToken: String): FirebaseSesion {
            val apiKey = requireApiKey()
            val respuesta =
                try {
                    api.refrescar(
                        url = "${AppConstants.FIREBASE_TOKEN_BASE_URL}?key=$apiKey",
                        request = FirebaseRefreshRequest(refreshToken = refreshToken),
                    )
                } catch (e: HttpException) {
                    throw ErrorDominio(
                        CodigoError.SESION_EXPIRADA,
                        "La sesion expiro. Inicia sesion nuevamente.",
                        e,
                    )
                } catch (e: IOException) {
                    throw ErrorDominio(CodigoError.RED, "Sin conexion. Revisa tu red e intenta nuevamente.", e)
                }

            val idToken = respuesta.idToken
            val nuevoRefresh = respuesta.refreshToken ?: refreshToken
            val uid = respuesta.userId
            if (idToken.isNullOrBlank() || uid.isNullOrBlank()) {
                throw ErrorDominio(CodigoError.SESION_EXPIRADA, "La sesion expiro. Inicia sesion nuevamente.")
            }
            return FirebaseSesion(
                uid = uid,
                email = "",
                idToken = idToken,
                refreshToken = nuevoRefresh,
                expiraEnEpochSegundos = expiraEn(respuesta.expiresIn),
            )
        }

        suspend fun enviarRecuperacion(email: String) {
            val apiKey = requireApiKey()
            try {
                api.enviarRecuperacion(
                    apiKey = apiKey,
                    request = FirebaseOobRequest(email = email),
                )
            } catch (e: HttpException) {
                // No se revela si el correo existe: se responde igual.
                if (mensajeError(e) == "EMAIL_NOT_FOUND") {
                    return
                }
                throw ErrorDominio(
                    CodigoError.SERVIDOR,
                    "No se pudo enviar el correo de recuperacion. Intenta nuevamente.",
                    e,
                )
            } catch (e: IOException) {
                throw ErrorDominio(CodigoError.RED, "Sin conexion. Revisa tu red e intenta nuevamente.", e)
            }
        }

        private fun requireApiKey(): String {
            val apiKey = (clavePrueba ?: BuildConfig.FIREBASE_API_KEY).trim()
            if (apiKey.isEmpty()) {
                throw ErrorDominio(
                    CodigoError.SERVIDOR,
                    "Firebase no esta configurado. Define FIREBASE_API_KEY en local.properties.",
                )
            }
            return apiKey
        }

        private fun expiraEn(expiresIn: String?): Long = System.currentTimeMillis() / 1000 + (expiresIn?.toLongOrNull() ?: 3600L)

        private fun mapearErrorLogin(e: HttpException): ErrorDominio {
            val codigo = mensajeError(e)
            return when {
                codigo in CODIGOS_CREDENCIALES ->
                    ErrorDominio(CodigoError.CREDENCIALES, "Correo o contrasena incorrectos.", e)
                codigo == "USER_DISABLED" ->
                    ErrorDominio(CodigoError.USUARIO_INACTIVO, "La cuenta esta deshabilitada.", e)
                codigo.startsWith("TOO_MANY_ATTEMPTS") ->
                    ErrorDominio(CodigoError.SERVIDOR, "Demasiados intentos. Intenta mas tarde.", e)
                else ->
                    ErrorDominio(CodigoError.SERVIDOR, "No se pudo iniciar sesion. Intenta nuevamente.", e)
            }
        }

        private fun mensajeError(e: HttpException): String {
            val crudo =
                try {
                    e.response()?.errorBody()?.string()
                } catch (_: IOException) {
                    null
                } ?: return ""
            return try {
                json
                    .decodeFromString<FirebaseErrorResponse>(crudo)
                    .error
                    ?.message
                    .orEmpty()
            } catch (_: SerializationException) {
                ""
            }
        }

        private companion object {
            val CODIGOS_CREDENCIALES =
                setOf(
                    "EMAIL_NOT_FOUND",
                    "INVALID_PASSWORD",
                    "INVALID_LOGIN_CREDENTIALS",
                    "USER_NOT_FOUND",
                    "INVALID_EMAIL",
                )
        }
    }
