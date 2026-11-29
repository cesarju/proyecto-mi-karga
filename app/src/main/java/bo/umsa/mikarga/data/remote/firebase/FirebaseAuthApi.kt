package bo.umsa.mikarga.data.remote.firebase

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url

/** Contrato con la API REST de Firebase Auth (Identity Toolkit). */
interface FirebaseAuthApi {
    @POST("v1/accounts:signInWithPassword")
    suspend fun iniciarSesion(
        @Query("key") apiKey: String,
        @Body request: FirebaseLoginRequest,
    ): FirebaseLoginResponse

    @POST("v1/accounts:sendOobCode")
    suspend fun enviarRecuperacion(
        @Query("key") apiKey: String,
        @Body request: FirebaseOobRequest,
    ): FirebaseOobResponse

    @POST
    suspend fun refrescar(
        @Url url: String,
        @Body request: FirebaseRefreshRequest,
    ): FirebaseRefreshResponse
}

@Serializable
data class FirebaseLoginRequest(
    val email: String,
    val password: String,
    // kotlinx.serialization omite los defaults al codificar; sin el flag
    // Firebase no devuelve idToken ni refreshToken.
    @EncodeDefault val returnSecureToken: Boolean = true,
)

@Serializable
data class FirebaseLoginResponse(
    @SerialName("idToken") val idToken: String? = null,
    @SerialName("refreshToken") val refreshToken: String? = null,
    @SerialName("expiresIn") val expiresIn: String? = null,
    @SerialName("localId") val localId: String? = null,
    @SerialName("email") val email: String? = null,
)

@Serializable
data class FirebaseOobRequest(
    @EncodeDefault val requestType: String = "PASSWORD_RESET",
    val email: String,
)

@Serializable
data class FirebaseOobResponse(
    val email: String? = null,
)

@Serializable
data class FirebaseRefreshRequest(
    @EncodeDefault @SerialName("grant_type") val grantType: String = "refresh_token",
    @SerialName("refresh_token") val refreshToken: String,
)

@Serializable
data class FirebaseRefreshResponse(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("expires_in") val expiresIn: String? = null,
    @SerialName("id_token") val idToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("user_id") val userId: String? = null,
)

@Serializable
data class FirebaseErrorResponse(
    val error: FirebaseError? = null,
)

@Serializable
data class FirebaseError(
    val code: Int? = null,
    val message: String? = null,
)
