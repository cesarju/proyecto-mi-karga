package bo.umsa.mikarga.domain.repository

import bo.umsa.mikarga.domain.model.Sesion
import kotlinx.coroutines.flow.StateFlow

/** Autenticacion, restauracion de sesion y recuperacion de contrasena. */
interface AuthRepository {
    /** Sesion activa; null cuando no hay usuario autenticado. */
    val sesion: StateFlow<Sesion?>

    /** Inicia sesion con correo o nombre de usuario. */
    suspend fun iniciarSesion(
        identificador: String,
        contrasena: String,
    ): Sesion

    /** Restaura la sesion persistida; null si no hay una valida. */
    suspend fun restaurarSesion(): Sesion?

    /** Cierra la sesion y limpia los datos locales. */
    suspend fun cerrarSesion()

    /** Envia el correo de recuperacion de Firebase. */
    suspend fun enviarRecuperacion(email: String)
}
