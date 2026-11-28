package bo.umsa.mikarga.domain.usecase

import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.NotificacionApp
import bo.umsa.mikarga.domain.model.PantallaNotificacion
import bo.umsa.mikarga.domain.model.TipoNotificacion
import bo.umsa.mikarga.domain.repository.NotificacionRepository
import bo.umsa.mikarga.domain.service.NotificationService
import bo.umsa.mikarga.domain.service.Reloj
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Bandeja in-app de notificaciones. */
class ObservarNotificacionesUseCase
    @Inject
    constructor(
        private val repositorio: NotificacionRepository,
    ) {
        operator fun invoke(): Flow<List<NotificacionApp>> = repositorio.observar()
    }

/** Marca una notificacion como leida al abrirla desde la bandeja. */
class MarcarNotificacionLeidaUseCase
    @Inject
    constructor(
        private val repositorio: NotificacionRepository,
    ) {
        suspend operator fun invoke(id: String): NotificacionApp = repositorio.marcarLeida(id)
    }

/** Aviso local al conductor cuando se le asigna una carga. */
class NotificarAsignacionCargaUseCase
    @Inject
    constructor(
        private val notificador: NotificationService,
        private val reloj: Reloj,
    ) {
        suspend operator fun invoke(
            carga: Carga,
            conductorNombre: String,
        ) {
            notificador.mostrar(
                NotificacionApp(
                    id = "not-asig-${carga.id}",
                    tipo = TipoNotificacion.ASIGNACION_CARGA,
                    titulo = "Carga asignada",
                    mensaje = "$conductorNombre, se te asigno la carga ${carga.id}. Revisa tu recorrido.",
                    pantalla = PantallaNotificacion.CARGA,
                    entidadId = carga.id,
                    creadaEnEpochSegundos = reloj.ahoraEpochSegundos(),
                ),
            )
        }
    }
