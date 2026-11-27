package bo.umsa.mikarga.data.auth

/** Acceso sincrono al token para el interceptor de OkHttp. */
interface TokenProvider {
    /** Token actual (Firebase ID token) o null si no hay sesion. */
    fun tokenActual(): String?

    /** Refresca el token bloqueando el hilo actual. Devuelve el nuevo token o null. */
    fun refrescarBloqueante(): String?

    /** La API respondio 401: se invalida la sesion local. */
    fun notificarNoAutorizado()
}
