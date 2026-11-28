package bo.umsa.mikarga.ui.screens.vehiculos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.domain.model.EstadoVehiculo

/** Alta y edicion de vehiculos. */
@Composable
fun VehiculoDialog(
    formulario: FormularioVehiculo,
    error: String?,
    guardando: Boolean,
    alCambiarPlaca: (String) -> Unit,
    alCambiarModelo: (String) -> Unit,
    alCambiarCapacidad: (String) -> Unit,
    alCambiarEstado: (EstadoVehiculo) -> Unit,
    alGuardar: () -> Unit,
    alCerrar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(if (formulario.esEdicion) "Editar vehiculo" else "Nuevo vehiculo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = formulario.placa,
                    onValueChange = alCambiarPlaca,
                    label = { Text("Placa (unica)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = formulario.modelo,
                    onValueChange = alCambiarModelo,
                    label = { Text("Modelo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = formulario.capacidad,
                    onValueChange = alCambiarCapacidad,
                    label = { Text("Capacidad (kg)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Estado", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    EstadoVehiculo.entries.forEach { estado ->
                        FilterChip(
                            selected = formulario.estado == estado,
                            onClick = { alCambiarEstado(estado) },
                            label = { Text(estado.etiqueta) },
                            modifier = Modifier.padding(end = 6.dp),
                        )
                    }
                }
                if (error != null) {
                    Text(text = error, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = alGuardar, enabled = !guardando) {
                Text(if (guardando) "Guardando..." else "Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = alCerrar, enabled = !guardando) { Text("Cancelar") }
        },
    )
}
