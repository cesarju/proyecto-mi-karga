package bo.umsa.mikarga.ui.screens.productos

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
import bo.umsa.mikarga.domain.model.CategoriaProducto

/** Dialogo de alta y edicion de producto. */
@Composable
fun ProductoDialog(
    formulario: FormularioProducto,
    error: String?,
    guardando: Boolean,
    alCambiarNombre: (String) -> Unit,
    alCambiarCategoria: (CategoriaProducto) -> Unit,
    alCambiarUnidad: (String) -> Unit,
    alCambiarPeso: (String) -> Unit,
    alCambiarPrecio: (String) -> Unit,
    alGuardar: () -> Unit,
    alCerrar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(if (formulario.esEdicion) "Editar producto" else "Nuevo producto") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement =
                    androidx.compose.foundation.layout.Arrangement
                        .spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = formulario.nombre,
                    onValueChange = alCambiarNombre,
                    label = { Text("Nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Categoria", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth()) {
                    CategoriaProducto.entries.forEach { categoria ->
                        FilterChip(
                            selected = formulario.categoria == categoria,
                            onClick = { alCambiarCategoria(categoria) },
                            label = { Text(categoria.etiqueta) },
                            modifier = Modifier.padding(end = 6.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = formulario.unidad,
                    onValueChange = alCambiarUnidad,
                    label = { Text("Unidad (kg, litro, unidad)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = formulario.peso,
                    onValueChange = alCambiarPeso,
                    label = { Text("Peso por unidad (kg)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = formulario.precio,
                    onValueChange = alCambiarPrecio,
                    label = { Text("Precio (Bs)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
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
