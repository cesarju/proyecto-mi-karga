package bo.umsa.mikarga.ui.screens.micarga

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import bo.umsa.mikarga.ui.common.EstadoCargaChip
import bo.umsa.mikarga.ui.common.formatearFecha
import bo.umsa.mikarga.ui.common.formatearKg
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold

/** Vista de solo lectura de la carga asignada al conductor. */
@Composable
fun MiCargaScreen(
    conductorId: String,
    alVolver: () -> Unit,
    viewModel: MiCargaViewModel = hiltViewModel(),
) {
    LaunchedEffect(conductorId) { viewModel.cargar(conductorId) }
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    SeccionScaffold("Mi carga", alVolver) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, null, viewModel::consumirMensaje)
            when {
                estado.cargando -> CircularProgressIndicator(modifier = Modifier.padding(24.dp))

                estado.carga == null ->
                    EstadoVacio(
                        titulo = "Sin carga asignada",
                        descripcion = "Cuando logistica te asigne una carga, veras aqui los productos y destinos.",
                        icono = Icons.Outlined.LocalShipping,
                        modifier = Modifier.fillMaxWidth(),
                    )

                else -> MiCargaContenido(estado)
            }
        }
    }
}

@Composable
private fun MiCargaContenido(estado: MiCargaUiState) {
    val carga = estado.carga ?: return
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Card(
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Carga ${carga.id.take(ID_LENGTH)}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        EstadoCargaChip(carga.estado)
                    }
                    Text(
                        text = "Vehiculo: ${estado.vehiculoPlaca.ifBlank { "Por asignar" }}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Creada: ${carga.creadaEnEpochSegundos.formatearFecha()}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Peso total: ${estado.pesoKg.formatearKg()}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
        item {
            Text(
                text = "Entregas por establecimiento",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        items(estado.pedidos, key = { it.pedidoId }) { pedido ->
            PedidoMiCargaItem(pedido)
        }
        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text("Historial", style = MaterialTheme.typography.titleMedium)
        }
        items(carga.historial, key = { "${it.estado}-${it.fechaEpochSegundos}" }) { evento ->
            Text(
                text = "${evento.estado.etiqueta} · ${evento.fechaEpochSegundos.formatearFecha()}",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = evento.detalle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PedidoMiCargaItem(pedido: PedidoMiCarga) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = pedido.establecimiento, style = MaterialTheme.typography.titleMedium)
            Text(
                text = pedido.direccion,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            pedido.items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = item.nombreProducto,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${item.cantidad} x ${item.pesoUnitarioKg.formatearKg()}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

private const val ID_LENGTH = 8
