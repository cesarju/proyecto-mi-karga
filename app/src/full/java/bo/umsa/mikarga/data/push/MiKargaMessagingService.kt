package bo.umsa.mikarga.data.push

import bo.umsa.mikarga.domain.model.NotificacionApp
import bo.umsa.mikarga.domain.service.NotificacionPushMapper
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Servicio FCM del flavor full: guarda la notificacion y abre la pantalla correcta. */
@AndroidEntryPoint
class MiKargaMessagingService : FirebaseMessagingService() {
    @Inject
    lateinit var notificador: NotificacionRemotaService

    @Inject
    lateinit var gestorTokens: GestorTokensPushImpl

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        alcance.launch { gestorTokens.registrarTokenRotado(token) }
    }

    override fun onMessageReceived(mensaje: RemoteMessage) {
        super.onMessageReceived(mensaje)
        alcance.launch { notificador.mostrar(mensaje.aNotificacion()) }
    }

    override fun onDestroy() {
        alcance.cancel()
        super.onDestroy()
    }

    private fun RemoteMessage.aNotificacion(): NotificacionApp =
        NotificacionPushMapper.mapear(
            datos = data,
            titulo = notification?.title,
            cuerpo = notification?.body,
            enviadoEnEpochMilis = sentTime,
        )
}
