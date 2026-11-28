package bo.umsa.mikarga.domain.service

import bo.umsa.mikarga.domain.model.NotificacionApp
import bo.umsa.mikarga.domain.model.PantallaNotificacion
import bo.umsa.mikarga.domain.model.TipoNotificacion
import java.util.UUID

/**
 * Traduce el payload de FCM al modelo de dominio. Se mantiene puro para que el
 * mapeo de pantallas y deep links se verifique con pruebas JVM.
 */
object NotificacionPushMapper {
    fun mapear(
        datos: Map<String, String?>,
        titulo: String?,
        cuerpo: String?,
        enviadoEnEpochMilis: Long?,
    ): NotificacionApp {
        val pantalla =
            runCatching { PantallaNotificacion.valueOf(datos["screen"].orEmpty()) }
                .getOrDefault(PantallaNotificacion.HISTORIAL)
        val tipo =
            when (datos["kind"]) {
                "load_assigned" -> TipoNotificacion.ASIGNACION_CARGA
                "critical_recalculation" -> TipoNotificacion.RECALCULO_CRITICO
                else -> TipoNotificacion.INCIDENCIA
            }
        return NotificacionApp(
            id = datos["notificationId"] ?: UUID.randomUUID().toString(),
            tipo = tipo,
            titulo = titulo ?: "MiKarga",
            mensaje = cuerpo ?: datos["body"] ?: "Tienes un aviso nuevo.",
            pantalla = pantalla,
            entidadId = datos["entityId"].orEmpty(),
            creadaEnEpochSegundos =
                enviadoEnEpochMilis?.let { it / 1_000L }
                    ?: System.currentTimeMillis() / 1_000L,
        )
    }
}
