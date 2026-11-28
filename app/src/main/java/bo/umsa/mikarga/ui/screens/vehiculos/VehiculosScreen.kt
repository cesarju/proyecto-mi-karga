package bo.umsa.mikarga.ui.screens.vehiculos

import androidx.compose.animation.animateContentSize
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.Vehiculo
import bo.umsa.mikarga.ui.common.EstadoVehiculoChip
import bo.umsa.mikarga.ui.common.formatearKg
import bo.umsa.mikarga.ui.screens.common.ConfirmarDialogo
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold

/** Flota con gestion para admin/logistica y solo lectura para el conductor. */
@Composable
fun VehiculosScreen(
    alVolver: () -> Unit,
    puedeGestionar: Boolean,
    viewModel: VehiculosViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    SeccionScaffold("Vehiculos", alVolver) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, estado.mensaje, viewModel::consumirMensaje)
            if (puedeGestionar) {
                Button(
                    onClick = viewModel::abrirCrear,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) { Text("Nuevo vehiculo") }
            }
            if (estado.cargando) {
                CircularProgressIndicator(modifier = Modifier.padding(24.dp))
            } else if (estado.vehiculos.isEmpty()) {
                EstadoVacio(
                    titulo = "No hay vehiculos",
                    descripcion = "Registra un vehiculo con placa unica y capacidad en kilogramos.",
                    icono = Icons.Outlined.LocalShipping,
                    textoAccion = if (puedeGestionar) "Nuevo vehiculo" else null,
                    alAccion = if (puedeGestionar) viewModel::abrirCrear else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(estado.vehiculos, key = { it.id }) { vehiculo ->
                        VehiculoItem(
                            vehiculo = vehiculo,
                            puedeGestionar = puedeGestionar,
                            alEditar = { viewModel.abrirEditar(vehiculo) },
                            alCambiarEstado = { viewModel.solicitarCambioEstado(vehiculo, it) },
                        )
                    }
                }
            }
        }
    }

    estado.formulario?.let { formulario ->
        VehiculoDialog(
            formulario = formulario,
            error = estado.errorFormulario,
            guardando = estado.guardando,
            alCambiarPlaca = viewModel::cambiarPlaca,
            alCambiarModelo = viewModel::cambiarModelo,
            alCambiarCapacidad = viewModel::cambiarCapacidad,
            alCambiarEstado = viewModel::cambiarEstadoFormulario,
            alGuardar = viewModel::guardar,
            alCerrar = viewModel::cerrarFormulario,
        )
    }
    estado.confirmacion?.let { confirmacion ->
        ConfirmarDialogo(
            titulo = "Cambiar estado del vehiculo",
            mensaje = "El vehiculo ${confirmacion.vehiculo.placa} pasara a ${confirmacion.estado.etiqueta.lowercase()}.",
            alConfirmar = viewModel::confirmarCambioEstado,
            alCancelar = viewModel::cancelarCambioEstado,
            textoConfirmar = "Cambiar",
        )
    }
}

@Composable
private fun VehiculoItem(
    vehiculo: Vehiculo,
    puedeGestionar: Boolean,
    alEditar: () -> Unit,
    alCambiarEstado: (EstadoVehiculo) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = vehiculo.placa,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                EstadoVehiculoChip(vehiculo.estado)
            }
            Text(vehiculo.modelo)
            Text(
                text = "Capacidad: ${vehiculo.capacidadKg.formatearKg()}",
                style = MaterialTheme.typography.bodySmall,
            )
            if (puedeGestionar) {
                Row(modifier = Modifier.padding(top = 8.dp)) {
                    TextButton(onClick = alEditar) { Text("Editar") }
                    EstadoVehiculo.entries
                        .filter { it != vehiculo.estado }
                        .forEach { estado ->
                            TextButton(onClick = { alCambiarEstado(estado) }) {
                                Text(estado.etiqueta)
                            }
                        }
                }
            }
        }
    }
}
