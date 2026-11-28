package bo.umsa.mikarga

import bo.umsa.mikarga.domain.model.NotificacionApp
import bo.umsa.mikarga.domain.service.NotificationService

/** Utilidades compartidas por las pruebas unitarias de la fase A3. */
object A3Fixtures {
    /** Servicio de notificaciones falso: captura los avisos sin Android. */
    class NotificadorFalso : NotificationService {
        val enviados = mutableListOf<NotificacionApp>()

        override suspend fun mostrar(notificacion: NotificacionApp) {
            enviados.add(notificacion)
        }
    }
}
