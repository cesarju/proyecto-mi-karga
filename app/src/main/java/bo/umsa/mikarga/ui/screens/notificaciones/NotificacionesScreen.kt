package bo.umsa.mikarga.ui.screens.notificaciones

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.domain.model.NotificacionApp
import bo.umsa.mikarga.domain.model.PantallaNotificacion
import bo.umsa.mikarga.domain.model.TipoNotificacion
import bo.umsa.mikarga.ui.common.formatearFecha
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold

/** Bandeja de notificaciones: al abrir una se marca leida y se navega. */
@Composable
fun NotificacionesScreen(
    alVolver: () -> Unit,
    alAbrir: (PantallaNotificacion, String) -> Unit,
    viewModel: NotificacionesViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    SeccionScaffold("Notificaciones", alVolver) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, null, viewModel::limpiarError)
            when {
                estado.cargando -> {
                    CircularProgressIndicator(modifier = Modifier.padding(24.dp))
                }

                estado.notificaciones.isEmpty() -> {
                    EstadoVacio(
                        titulo = "Sin notificaciones",
                        descripcion = "Los avisos de cargas, rutas e incidencias aparecerán aquí.",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(estado.notificaciones, key = { it.id }) { notificacion ->
                            NotificacionItem(
                                notificacion = notificacion,
                                alAbrir = {
                                    viewModel.marcarLeida(notificacion.id)
                                    viewModel.registrarApertura(notificacion)
                                    alAbrir(notificacion.pantalla, notificacion.entidadId)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificacionItem(
    notificacion: NotificacionApp,
    alAbrir: () -> Unit,
) {
    Card(
        onClick = alAbrir,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(12.dp),
        ) {
            Icon(
                imageVector = iconoNotificacion(notificacion.tipo),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = notificacion.titulo,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    if (!notificacion.leida) {
                        Box(
                            modifier =
                                Modifier
                                    .size(8.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primary,
                                        CircleShape,
                                    ),
                        )
                    }
                }
                Text(
                    text = notificacion.mensaje,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = notificacion.creadaEnEpochSegundos.formatearFecha(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun iconoNotificacion(tipo: TipoNotificacion): ImageVector =
    when (tipo) {
        TipoNotificacion.ASIGNACION_CARGA -> Icons.Outlined.Assignment
        TipoNotificacion.RECALCULO_CRITICO -> Icons.Outlined.Route
        TipoNotificacion.INCIDENCIA -> Icons.Outlined.Warning
    }
