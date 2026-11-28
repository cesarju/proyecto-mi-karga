package bo.umsa.mikarga.data.push

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import bo.umsa.mikarga.domain.model.NotificacionApp
import bo.umsa.mikarga.domain.repository.NotificacionRepository
import bo.umsa.mikarga.domain.service.AnaliticaEventos
import bo.umsa.mikarga.domain.service.EventosAnalitica
import bo.umsa.mikarga.domain.service.NotificationService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Publica en la bandeja y en el sistema las notificaciones recibidas por FCM. */
@Singleton
class NotificacionRemotaService
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val repositorio: NotificacionRepository,
        private val analitica: AnaliticaEventos,
    ) : NotificationService {
        override suspend fun mostrar(notificacion: NotificacionApp) {
            repositorio.guardar(notificacion)
            if (!puedeNotificar()) return
            crearCanal()
            val intencion =
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(
                        "mikarga://notificacion/${notificacion.pantalla.name}/${Uri.encode(notificacion.entidadId)}",
                    ),
                ).setPackage(context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            analitica.registrarEvento(
                EventosAnalitica.NOTIFICACION_ABIERTA,
                mapOf(
                    "notificacion_id" to notificacion.id,
                    "tipo" to notificacion.tipo.name,
                    "pantalla" to notificacion.pantalla.name,
                    "origen" to "bandeja_sistema",
                ),
            )
            val pendiente =
                PendingIntent.getActivity(
                    context,
                    notificacion.id.hashCode(),
                    intencion,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            val aviso =
                NotificationCompat
                    .Builder(context, CANAL_ID)
                    .setSmallIcon(android.R.drawable.stat_notify_more)
                    .setContentTitle(notificacion.titulo)
                    .setContentText(notificacion.mensaje)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(notificacion.mensaje))
                    .setAutoCancel(true)
                    .setContentIntent(pendiente)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .build()
            NotificationManagerCompat.from(context).notify(notificacion.id.hashCode(), aviso)
        }

        private fun puedeNotificar(): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }

        fun crearCanal() {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val canal =
                android.app.NotificationChannel(
                    CANAL_ID,
                    "MiKarga",
                    android.app.NotificationManager.IMPORTANCE_HIGH,
                )
            canal.description = "Avisos de cargas, rutas e incidencias"
            NotificationManagerCompat.from(context).createNotificationChannel(canal)
        }

        private companion object {
            const val CANAL_ID = "mikarga_a3"
        }
    }
