package bo.umsa.mikarga.data.remote.dto

import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Tienda
import bo.umsa.mikarga.domain.model.Usuario
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Fila de public.users (PostgREST). */
@Serializable
data class UsuarioDto(
    @SerialName("id") val id: String,
    @SerialName("name") val nombre: String,
    @SerialName("username") val username: String,
    @SerialName("email") val email: String,
    @SerialName("role") val rol: String,
    @SerialName("store_id") val storeId: String? = null,
    @SerialName("active") val activo: Boolean = true,
) {
    fun aDominio(): Usuario? {
        val rolDominio = Rol.desdeCodigo(rol) ?: return null
        return Usuario(
            id = id,
            nombre = nombre,
            username = username,
            email = email,
            rol = rolDominio,
            storeId = storeId,
            activo = activo,
        )
    }
}

/** Fila de public.stores usada en el selector de tiendas. */
@Serializable
data class TiendaDto(
    @SerialName("id") val id: String,
    @SerialName("name") val nombre: String,
) {
    fun aDominio(): Tienda = Tienda(id = id, nombre = nombre)
}

@Serializable
data class ResolveUsernameRequest(
    val username: String,
)

@Serializable
data class ResolveUsernameResponse(
    val email: String,
)

/** Cuerpo de la Edge Function admin-users. */
@Suppress("LongParameterList")
@Serializable
data class AdminUsersRequest(
    val action: String,
    val userId: String? = null,
    val name: String? = null,
    val username: String? = null,
    val email: String? = null,
    val password: String? = null,
    val role: String? = null,
    val storeId: String? = null,
    val active: Boolean? = null,
)

@Serializable
data class AdminUsersResponse(
    val users: List<UsuarioDto>? = null,
    val user: UsuarioDto? = null,
)

/** Error uniforme de las Edge Functions y de Supabase. */
@Serializable
data class ApiErrorDto(
    val error: ApiErrorDetalle? = null,
    val message: String? = null,
    val code: String? = null,
)

@Serializable
data class ApiErrorDetalle(
    val code: String? = null,
    val message: String? = null,
)
