package bo.umsa.mikarga.domain.model

/** Motivo de una notificacion local o futura notificacion push. */
enum class TipoNotificacion {
    ASIGNACION_CARGA,
    RECALCULO_CRITICO,
    INCIDENCIA,
}

/** Pantalla que debe abrir el usuario al tocar la notificacion. */
enum class PantallaNotificacion {
    CARGA,
    RUTA,
    INCIDENCIAS,
    HISTORIAL,
    SUPERVISION,
}

/** Notificacion persistida en la bandeja in-app y enviada al sistema. */
@Suppress("LongParameterList")
data class NotificacionApp(
    val id: String,
    val tipo: TipoNotificacion,
    val titulo: String,
    val mensaje: String,
    val pantalla: PantallaNotificacion,
    val entidadId: String,
    val leida: Boolean = false,
    val creadaEnEpochSegundos: Long,
)
