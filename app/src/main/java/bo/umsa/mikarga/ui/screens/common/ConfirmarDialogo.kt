package bo.umsa.mikarga.ui.screens.common

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/** Dialogo de confirmacion reutilizable para cambios de estado y aprobaciones. */
@Composable
fun ConfirmarDialogo(
    titulo: String,
    mensaje: String,
    alConfirmar: () -> Unit,
    alCancelar: () -> Unit,
    textoConfirmar: String = "Confirmar",
) {
    AlertDialog(
        onDismissRequest = alCancelar,
        title = { Text(titulo) },
        text = { Text(mensaje) },
        confirmButton = {
            TextButton(onClick = alConfirmar) { Text(textoConfirmar) }
        },
        dismissButton = {
            TextButton(onClick = alCancelar) { Text("Cancelar") }
        },
    )
}
