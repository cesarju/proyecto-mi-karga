package bo.umsa.mikarga.domain.model

import kotlinx.serialization.Serializable

/**
 * Sesion autenticada: tokens de Firebase y perfil de Supabase.
 *
 * `expiraEnEpochSegundos` corresponde al `expiresIn` de Firebase sumado al
 * momento del login. Se refresca el token con margen de 60 segundos.
 */
@Serializable
data class Sesion(
    val uid: String,
    val idToken: String,
    val refreshToken: String,
    val expiraEnEpochSegundos: Long,
    val usuario: Usuario,
) {
    fun tokenVigente(ahoraEpochSegundos: Long): Boolean = expiraEnEpochSegundos - ahoraEpochSegundos > MARGEN_REFRESCO_SEGUNDOS

    companion object {
        const val MARGEN_REFRESCO_SEGUNDOS = 60L
    }
}
