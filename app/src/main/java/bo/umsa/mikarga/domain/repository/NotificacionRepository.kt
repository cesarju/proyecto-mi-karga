package bo.umsa.mikarga.domain.repository

import bo.umsa.mikarga.domain.model.NotificacionApp
import kotlinx.coroutines.flow.Flow

/** Bandeja de notificaciones dentro de la app. */
interface NotificacionRepository {
    fun observar(): Flow<List<NotificacionApp>>

    suspend fun listar(): List<NotificacionApp>

    suspend fun guardar(notificacion: NotificacionApp): NotificacionApp

    suspend fun marcarLeida(id: String): NotificacionApp
}
