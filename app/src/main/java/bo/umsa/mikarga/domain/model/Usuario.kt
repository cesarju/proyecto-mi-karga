package bo.umsa.mikarga.domain.model

import kotlinx.serialization.Serializable

/** Perfil de usuario de MiKarga (tabla public.users). */
@Serializable
data class Usuario(
    val id: String,
    val nombre: String,
    val username: String,
    val email: String,
    val rol: Rol,
    val storeId: String? = null,
    val activo: Boolean = true,
)

/** Tienda o punto de entrega, usado al crear usuarios con rol store. */
data class Tienda(
    val id: String,
    val nombre: String,
)

/** Datos para crear un usuario desde la pantalla de administracion. */
data class NuevoUsuario(
    val nombre: String,
    val username: String,
    val email: String,
    val contrasena: String,
    val rol: Rol,
    val storeId: String? = null,
)

/** Datos editables de un usuario existente (la contrasena no se cambia aqui). */
data class EditarUsuario(
    val userId: String,
    val nombre: String,
    val username: String,
    val email: String,
    val rol: Rol,
    val storeId: String? = null,
)
