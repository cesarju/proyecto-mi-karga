package bo.umsa.mikarga.ui.screens.incidencias

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.domain.model.Incidencia
import bo.umsa.mikarga.ui.common.SeveridadIncidenciaChip
import bo.umsa.mikarga.ui.common.formatearFecha
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold

/** Bandeja de solo lectura con las incidencias reportadas en la ruta. */
@Composable
fun IncidenciasScreen(
    alVolver: () -> Unit,
    viewModel: IncidenciasViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.cargar() }
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    SeccionScaffold(titulo = "Incidencias", alVolver = alVolver) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, null, viewModel::limpiarMensajes)
            when {
                estado.cargando -> CircularProgressIndicator(modifier = Modifier.padding(24.dp))

                estado.incidencias.isEmpty() ->
                    EstadoVacio(
                        titulo = "Sin incidencias",
                        descripcion = "No hay incidencias reportadas por los conductores.",
                        icono = Icons.Outlined.Warning,
                        modifier = Modifier.fillMaxWidth(),
                    )

                else ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(estado.incidencias, key = { it.id }) { incidencia ->
                            IncidenciaItem(
                                incidencia = incidencia,
                                estadoCarga = estado.cargasPorId[incidencia.cargaId],
                            )
                        }
                    }
            }
        }
    }
}

@Composable
private fun IncidenciaItem(
    incidencia: Incidencia,
    estadoCarga: String?,
) {
    Card(
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = incidencia.tipo.etiqueta,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                SeveridadIncidenciaChip(incidencia.severidad)
            }
            Text(incidencia.descripcion, style = MaterialTheme.typography.bodyMedium)
            val detalleCarga =
                if (estadoCarga.isNullOrBlank()) {
                    ""
                } else {
                    " · Estado: $estadoCarga"
                }
            Text(
                text = "Carga ${incidencia.cargaId}$detalleCarga",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = "Reportada: ${incidencia.creadaEnEpochSegundos.formatearFecha()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
