package bo.umsa.mikarga.data.remote

import kotlinx.serialization.Serializable
import retrofit2.http.GET

/** Respuesta de health check de una Edge Function de Supabase. */
@Serializable
data class HealthDto(
    val status: String = "ok",
)

/** Contrato Retrofit con el backend Supabase (Edge Functions). */
interface MiKargaApi {
    @GET("functions/v1/health")
    suspend fun health(): HealthDto
}
