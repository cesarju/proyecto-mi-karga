package bo.umsa.mikarga.ui.screens.cargas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.ui.common.EstadoCargaChip
import bo.umsa.mikarga.ui.common.formatearFecha
import bo.umsa.mikarga.ui.common.formatearKg

/** Formulario para agrupar pedidos aprobados y asignar vehiculo y conductor. */
@Composable
fun CrearCargaDialog(
    estado: CargasUiState,
    alAlternarPedido: (String) -> Unit,
    alSeleccionarVehiculo: (String) -> Unit,
    alSeleccionarConductor: (String) -> Unit,
    pesoKg: Double,
    capacidadKg: Double,
    guardando: Boolean,
    alGuardar: () -> Unit,
    alCerrar: () -> Unit,
) {
    val formulario = estado.formulario ?: return
    val aprobados = estado.pedidos.filter { it.estado == EstadoPedido.APROBADO }

    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Nueva carga") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Pedidos aprobados", style = MaterialTheme.typography.titleSmall)
                if (aprobados.isEmpty()) {
                    Text(
                        text = "No hay pedidos aprobados. Aprueba esos pedidos antes de crear una carga.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                aprobados.forEach { pedido ->
                    val tienda = estado.establecimientos.firstOrNull { it.id == pedido.storeId }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = pedido.id in formulario.pedidoIds,
                            onCheckedChange = { alAlternarPedido(pedido.id) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = tienda?.nombre ?: "Tienda ${pedido.storeId.take(8)}")
                            Text(
                                text = pedido.items.joinToString { "${it.nombreProducto} x ${it.cantidad}" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Vehiculo", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.fillMaxWidth()) {
                    estado.vehiculos
                        .filter { it.estado != EstadoVehiculo.FUERA_DE_SERVICIO }
                        .forEach { vehiculo ->
                            FilterChip(
                                selected = formulario.vehiculoId == vehiculo.id,
                                onClick = { alSeleccionarVehiculo(vehiculo.id) },
                                label = { Text(vehiculo.placa) },
                                modifier = Modifier.padding(end = 6.dp),
                            )
                        }
                }
                if (capacidadKg > 0.0) {
                    Text(
                        text = "Capacidad: ${capacidadKg.formatearKg()}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Text("Conductor", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.fillMaxWidth()) {
                    estado.conductores.forEach { conductor ->
                        FilterChip(
                            selected = formulario.conductorId == conductor.id,
                            onClick = { alSeleccionarConductor(conductor.id) },
                            label = { Text(conductor.nombre) },
                            modifier = Modifier.padding(end = 6.dp),
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                BarraProgreso(pesoKg, capacidadKg)
                if (estado.error != null) {
                    Text(text = estado.error, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = alGuardar, enabled = !guardando) {
                Text(if (guardando) "Creando..." else "Crear carga")
            }
        },
        dismissButton = {
            TextButton(onClick = alCerrar, enabled = !guardando) { Text("Cancelar") }
        },
    )
}

/** Detalle de una carga: destinos, peso, historial y transiciones permitidas. */
@Composable
fun CargaDetalleDialog(
    carga: Carga,
    estado: CargasUiState,
    pesoKg: Double,
    capacidadKg: Double,
    destinos: Set<EstadoCarga>,
    alCambiarEstado: (EstadoCarga) -> Unit,
    alCerrar: () -> Unit,
) {
    val vehiculo = estado.vehiculos.firstOrNull { it.id == carga.vehiculoId }
    val conductor = estado.conductores.firstOrNull { it.id == carga.conductorId }

    AlertDialog(
        onDismissRequest = alCerrar,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Carga ${carga.id.take(8)}", modifier = Modifier.weight(1f))
                EstadoCargaChip(carga.estado)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Vehiculo: ${vehiculo?.placa ?: "Sin asignar"} · ${vehiculo?.modelo.orEmpty()}")
                Text("Conductor: ${conductor?.nombre ?: "Sin asignar"}")
                Text("Creada: ${carga.creadaEnEpochSegundos.formatearFecha()}")

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Pedidos y productos", style = MaterialTheme.typography.titleSmall)
                carga.pedidoIds.forEach { pedidoId ->
                    val pedido = estado.pedidos.firstOrNull { it.id == pedidoId }
                    val tienda = estado.establecimientos.firstOrNull { it.id == pedido?.storeId }
                    Text(
                        text = tienda?.nombre ?: "Pedido ${pedidoId.take(8)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    pedido?.items?.forEach { item ->
                        Text(
                            text = "  · ${item.nombreProducto} x ${item.cantidad} (${item.pesoUnitarioKg.formatearKg()}/u)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                BarraProgreso(pesoKg, capacidadKg)

                Text("Historial", style = MaterialTheme.typography.titleSmall)
                carga.historial.forEach { evento ->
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
                if (estado.error != null) {
                    Text(text = estado.error, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Row {
                destinos.forEach { destino ->
                    TextButton(onClick = { alCambiarEstado(destino) }) {
                        Text(destino.etiqueta)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = alCerrar) { Text("Cerrar") }
        },
    )
}
