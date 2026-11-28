package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.NotificacionApp
import bo.umsa.mikarga.domain.repository.NotificacionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Bandeja de notificaciones en memoria, observable en tiempo real. */
@Singleton
class FakeNotificacionRepository
    @Inject
    constructor() : NotificacionRepository {
        private val notificaciones = mutableListOf<NotificacionApp>()
        private val bloqueo = Mutex()
        private val flujo = MutableStateFlow<List<NotificacionApp>>(emptyList())

        override fun observar(): Flow<List<NotificacionApp>> = flujo.asStateFlow()

        override suspend fun listar(): List<NotificacionApp> = bloqueo.withLock { notificaciones.toList() }

        override suspend fun guardar(notificacion: NotificacionApp): NotificacionApp =
            bloqueo.withLock {
                val indice = notificaciones.indexOfFirst { it.id == notificacion.id }
                if (indice >= 0) {
                    notificaciones[indice] = notificacion
                } else {
                    notificaciones.add(0, notificacion)
                }
                flujo.value = notificaciones.sortedByDescending { it.creadaEnEpochSegundos }
                notificacion
            }

        override suspend fun marcarLeida(id: String): NotificacionApp =
            bloqueo.withLock {
                val indice =
                    notificaciones.indexOfFirst { it.id == id }.takeIf { it >= 0 }
                        ?: throw NoSuchElementException("No se encontro la notificacion.")
                val actualizada = notificaciones[indice].copy(leida = true)
                notificaciones[indice] = actualizada
                flujo.value = notificaciones.sortedByDescending { it.creadaEnEpochSegundos }
                actualizada
            }
    }
