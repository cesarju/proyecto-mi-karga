package bo.umsa.mikarga.ui.screens.establecimientos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.domain.model.TipoEstablecimiento
import bo.umsa.mikarga.ui.screens.common.UbicacionSelector

/** Formulario con selector de mapa y campos manuales de coordenadas. */
@Composable
fun EstablecimientoDialog(
    formulario: FormularioEstablecimiento,
    error: String?,
    guardando: Boolean,
    alCambiarNombre: (String) -> Unit,
    alCambiarTipo: (TipoEstablecimiento) -> Unit,
    alCambiarDireccion: (String) -> Unit,
    alCambiarLatitud: (String) -> Unit,
    alCambiarLongitud: (String) -> Unit,
    alElegirCoordenadas: (Double, Double) -> Unit,
    alGuardar: () -> Unit,
    alCerrar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(if (formulario.esEdicion) "Editar establecimiento" else "Nuevo establecimiento") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = formulario.nombre,
                    onValueChange = alCambiarNombre,
                    label = { Text("Nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Tipo", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth()) {
                    TipoEstablecimiento.entries.forEach { tipo ->
                        FilterChip(
                            selected = formulario.tipo == tipo,
                            onClick = { alCambiarTipo(tipo) },
                            label = { Text(tipo.etiqueta) },
                            modifier = Modifier.padding(end = 6.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = formulario.direccion,
                    onValueChange = alCambiarDireccion,
                    label = { Text("Direccion") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                UbicacionSelector(
                    latitud = formulario.latitud.toDoubleOrNull() ?: 0.0,
                    longitud = formulario.longitud.toDoubleOrNull() ?: 0.0,
                    alElegir = alElegirCoordenadas,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = formulario.latitud,
                        onValueChange = alCambiarLatitud,
                        label = { Text("Latitud") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = formulario.longitud,
                        onValueChange = alCambiarLongitud,
                        label = { Text("Longitud") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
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
