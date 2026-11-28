package bo.umsa.mikarga.domain.service

/** Cola offline de posiciones: programa y ejecuta lotes hacia la Edge Function. */
interface SincronizadorPosiciones {
    /** Programa un envio con restriccion de red y backoff exponencial. */
    fun programar()

    /** Envía un lote ordenado y marca las filas confirmadas. */
    suspend fun sincronizar(): Int

    companion object {
        const val NOMBRE_TRABAJO = "mikarga-sincronizar-posiciones"
        const val TAMANO_LOTE = 100
        const val MAX_REINTENTOS = 5
    }
}
