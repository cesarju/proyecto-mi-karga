package bo.umsa.mikarga.domain.service

/** Ciclo de vida del token FCM en `device_tokens`. */
interface GestorTokensPush {
    /** Obtiene el token actual y lo asocia al usuario autenticado. */
    suspend fun registrar(uid: String)

    /** Borra el token del usuario al cerrar sesion. */
    suspend fun eliminar()
}

/** Implementacion inerte del flavor demo. */
object GestorTokensPushVacio : GestorTokensPush {
    override suspend fun registrar(uid: String) = Unit

    override suspend fun eliminar() = Unit
}
