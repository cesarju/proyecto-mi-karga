package bo.umsa.mikarga.domain.service

import bo.umsa.mikarga.domain.model.NotificacionApp

/**
 * Contrato de notificaciones. La fase demo usa notificaciones locales de Android;
 * el modo full podra sustituir la implementacion por FCM sin tocar casos de uso.
 */
interface NotificationService {
    suspend fun mostrar(notificacion: NotificacionApp)
}
