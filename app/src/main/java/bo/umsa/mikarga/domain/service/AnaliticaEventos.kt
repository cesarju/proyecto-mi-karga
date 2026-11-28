package bo.umsa.mikarga.domain.service

import javax.inject.Inject

/**
 * Abstraccion de analitica y reporte de errores. La UI y el dominio no conocen
 * al proveedor: cada flavor enlaza su implementacion (no-op en demo, Firebase
 * en full).
 */
interface AnaliticaEventos {
    fun registrarEvento(
        nombre: String,
        parametros: Map<String, String> = emptyMap(),
    )

    fun registrarError(
        error: Throwable,
        parametros: Map<String, String> = emptyMap(),
    )
}

/** Eventos instrumentados en el flujo central del negocio (claves literales). */
object EventosAnalitica {
    const val RUTA_INICIADA = "ruta_iniciada"
    const val RUTA_FINALIZADA = "ruta_finalizada"
    const val PARADA_COMPLETADA = "parada_completada"
    const val INCIDENCIA_REGISTRADA = "incidencia_registrada"
    const val NOTIFICACION_ABIERTA = "notificacion_abierta"
    const val RECALCULO_RECIBIDO = "recalculo_recibido"
}

/** Implementacion por defecto: demo o dispositivos sin configuracion de Firebase. */
class AnaliticaEventosVacio
    @Inject
    constructor() : AnaliticaEventos {
        override fun registrarEvento(
            nombre: String,
            parametros: Map<String, String>,
        ) = Unit

        override fun registrarError(
            error: Throwable,
            parametros: Map<String, String>,
        ) = Unit
    }
