package bo.umsa.mikarga.domain.service

/**
 * Cola offline de entregas, evidencias e incidencias (FASE B4).
 *
 * El orden de sincronizacion es evidencias -> entregas -> incidencias. Cada
 * elemento se envia con el mismo `clientId` generado en el dispositivo, por lo
 * que un reintento nunca duplica filas en el backend.
 */
interface SincronizadorEntregas {
    /** Programa un envio con restriccion de red y backoff exponencial. */
    fun programar()

    /** Envia un lote ordenado y devuelve cuantos registros confirmo el backend. */
    suspend fun sincronizar(): Int

    companion object {
        const val NOMBRE_TRABAJO = "mikarga-sincronizar-entregas"
        const val TAMANO_LOTE = 20
        const val MAX_REINTENTOS = 5
    }
}

/** Implementacion inerte del flavor demo: no hay red ni cola remota. */
object SincronizadorEntregasVacio : SincronizadorEntregas {
    override fun programar() = Unit

    override suspend fun sincronizar(): Int = 0
}
