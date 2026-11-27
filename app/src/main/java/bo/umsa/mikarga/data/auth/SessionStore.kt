package bo.umsa.mikarga.data.auth

import bo.umsa.mikarga.domain.model.Sesion
import kotlinx.coroutines.flow.StateFlow

/**
 * Persistencia de la sesion. `leer()` puede tocar disco; `sesion` es el flujo
 * observable que usa la UI.
 */
interface SessionStore {
    val sesion: StateFlow<Sesion?>

    fun leer(): Sesion?

    fun guardar(sesion: Sesion)

    fun limpiar()
}
