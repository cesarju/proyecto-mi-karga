package bo.umsa.mikarga.ui.screens.rutas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.ui.common.formatearEta
import bo.umsa.mikarga.ui.common.formatearKm
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.MapaRuta
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold

/** Previsualizacion logistica: mapa, orden numerado, distancia total y ETA. */
@Composable
fun PreviewRutaScreen(
    alVolver: () -> Unit,
    viewModel: PreviewRutaViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.inicializar() }
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    SeccionScaffold("Previsualizar ruta", alVolver) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, estado.mensaje, viewModel::consumirMensaje)
            when {
                estado.cargando -> CircularProgressIndicator(modifier = Modifier.padding(24.dp))

                estado.ruta == null ->
                    EstadoVacio(
                        titulo = "Sin cargas para previsualizar",
                        descripcion = "Cuando logistica asigne una carga aparecera su ruta sugerida.",
                        modifier = Modifier.fillMaxWidth(),
                    )

                else -> {
                    val ruta = estado.ruta ?: return@Column
                    FiltroCargas(estado.cargas.map { it.id }, estado.cargaId, viewModel::seleccionarCarga)
                    MapaRuta(ruta = ruta, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Distancia total: ${ruta.distanciaTotalKm.formatearKm()}")
                            Text("ETA total: ${ruta.etaTotalMinutos.formatearEta()}")
                            Text("Version de la ruta: ${ruta.version}")
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(ruta.paradas, key = { it.id }) { parada ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("${parada.orden}. ${parada.nombre}", style = MaterialTheme.typography.titleMedium)
                                    Text(parada.direccion, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "Llegada estimada: ${parada.etaMinutosAcumulado.formatearEta()}",
                                        style = MaterialTheme.typography.bodySmall,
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
private fun FiltroCargas(
    cargas: List<String>,
    seleccionada: String?,
    alSeleccionar: (String) -> Unit,
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        cargas.forEach { id ->
            FilterChip(
                selected = id == seleccionada,
                onClick = { alSeleccionar(id) },
                label = { Text(id.take(12)) },
                modifier = Modifier.padding(end = 6.dp),
            )
        }
    }
}
