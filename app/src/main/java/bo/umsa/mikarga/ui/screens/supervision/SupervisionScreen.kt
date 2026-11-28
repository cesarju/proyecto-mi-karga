package bo.umsa.mikarga.ui.screens.supervision

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.ui.common.etiqueta
import bo.umsa.mikarga.ui.common.formatearEta
import bo.umsa.mikarga.ui.common.formatearKm
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.MapaSupervision
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold

/** Supervision logistica/admin: rutas activas y detalle del conductor tocado. */
@Composable
fun SupervisionScreen(
    alVolver: () -> Unit,
    viewModel: SupervisionViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.inicializar() }
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    SeccionScaffold("Supervisión de rutas", alVolver) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, null, viewModel::consumirError)
            when {
                estado.cargando -> CircularProgressIndicator(modifier = Modifier.padding(24.dp))

                estado.conductores.isEmpty() ->
                    EstadoVacio(
                        titulo = "No hay conductores en recorrido",
                        descripcion = "Solo se muestran conductores con una ruta activa y paradas pendientes.",
                        modifier = Modifier.fillMaxWidth(),
                    )

                else -> {
                    Text(
                        "${estado.activos} conductores activos",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    MapaSupervision(
                        conductores = estado.conductores,
                        seleccionadoId = estado.seleccionadoId,
                        alSeleccionar = viewModel::seleccionar,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    estado.seleccionado?.let { PanelConductor(it) }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding =
                            androidx.compose.foundation.layout
                                .PaddingValues(16.dp),
                    ) {
                        items(estado.conductores, key = { it.conductorId }) { conductor ->
                            Card(
                                modifier =
                                    Modifier.fillMaxWidth().clickable { viewModel.seleccionar(conductor.conductorId) },
                                colors =
                                    if (conductor.conductorId == estado.seleccionadoId) {
                                        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                                    } else {
                                        CardDefaults.cardColors()
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text(conductor.nombre, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Carga ${conductor.ruta.cargaId.take(12)} · ${conductor.estadoRuta}",
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                    Text(
                                        conductor.etaRemota?.let { "ETA $it" }
                                            ?: "ETA ${conductor.etaMinutos} min",
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelConductor(conductor: ConductorSupervision) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(conductor.nombre, style = MaterialTheme.typography.titleMedium)
            Text("Carga: ${conductor.cargaId.ifBlank { conductor.ruta.cargaId }}")
            Text("Estado: ${conductor.estadoRuta} · Versión ${conductor.ruta.version}")
            Text(
                "Próxima parada: " +
                    (conductor.siguiente?.nombre ?: conductor.siguienteParadaRemotaId.ifBlank { "Ninguna" }),
            )
            Text("Distancia: ${conductor.distanciaSiguienteKm.formatearKm()}")
            Text(conductor.etaRemota?.let { "ETA: $it" } ?: "ETA: ${conductor.etaMinutos.formatearEta()}")
            Text("Paradas entregadas: ${conductor.entregadas}/${conductor.ruta.paradas.size}")
            conductor.ruta.paradas.forEach { parada ->
                Text("${parada.orden}. ${parada.nombre} · ${parada.estado.etiqueta()}")
            }
        }
    }
}
