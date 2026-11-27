package bo.umsa.mikarga.data.remote

import bo.umsa.mikarga.data.remote.dto.AdminUsersRequest
import bo.umsa.mikarga.data.remote.dto.AdminUsersResponse
import bo.umsa.mikarga.data.remote.dto.ResolveUsernameRequest
import bo.umsa.mikarga.data.remote.dto.ResolveUsernameResponse
import bo.umsa.mikarga.data.remote.dto.TiendaDto
import bo.umsa.mikarga.data.remote.dto.UsuarioDto
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

/** Respuesta de health check de una Edge Function de Supabase. */
@Serializable
data class HealthDto(
    val status: String = "ok",
)

/** Contrato Retrofit con Supabase (PostgREST y Edge Functions). */
interface MiKargaApi {
    @GET("functions/v1/health")
    suspend fun health(): HealthDto

    /**
     * Perfil propio. El token se pasa explicitamente porque durante el login
     * todavia no esta persistido en la sesion.
     */
    @GET("rest/v1/users")
    suspend fun obtenerUsuario(
        @Header("Authorization") authorization: String,
        @Query("id") id: String,
        @Query("select") select: String,
    ): List<UsuarioDto>

    @GET("rest/v1/stores")
    suspend fun listarTiendas(
        @Query("select") select: String = "id,name",
        @Query("order") order: String = "name.asc",
    ): List<TiendaDto>

    @POST("functions/v1/resolve-username")
    suspend fun resolverUsuario(
        @Body request: ResolveUsernameRequest,
    ): ResolveUsernameResponse

    @POST("functions/v1/admin-users")
    suspend fun adminUsers(
        @Body request: AdminUsersRequest,
    ): AdminUsersResponse
}
