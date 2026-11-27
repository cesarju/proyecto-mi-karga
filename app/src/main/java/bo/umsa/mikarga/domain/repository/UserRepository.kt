package bo.umsa.mikarga.domain.repository

import bo.umsa.mikarga.domain.model.EditarUsuario
import bo.umsa.mikarga.domain.model.NuevoUsuario
import bo.umsa.mikarga.domain.model.Tienda
import bo.umsa.mikarga.domain.model.Usuario

/** Gestion de usuarios por parte del administrador (Edge Function admin-users). */
interface UserRepository {
    suspend fun listarUsuarios(): List<Usuario>

    suspend fun listarTiendas(): List<Tienda>

    suspend fun crearUsuario(solicitud: NuevoUsuario): Usuario

    suspend fun actualizarUsuario(solicitud: EditarUsuario): Usuario

    suspend fun cambiarEstado(
        userId: String,
        activo: Boolean,
    ): Usuario
}
