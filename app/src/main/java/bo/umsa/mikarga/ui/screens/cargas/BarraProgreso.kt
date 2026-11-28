package bo.umsa.mikarga.ui.screens.cargas

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.ui.common.formatearKg

/** Peso actual frente a la capacidad del vehiculo, en tiempo real. */
@Composable
fun BarraProgreso(
    pesoKg: Double,
    capacidadKg: Double,
    modifier: Modifier = Modifier,
) {
    val progreso =
        if (capacidadKg <= 0.0) {
            0f
        } else {
            (pesoKg / capacidadKg).coerceIn(0.0, 1.0).toFloat()
        }
    Column(modifier = modifier.fillMaxWidth()) {
        LinearProgressIndicator(
            progress = { progreso },
            modifier = Modifier.fillMaxWidth().height(10.dp).padding(vertical = 2.dp),
        )
        Text(
            text = "${pesoKg.formatearKg()} / ${capacidadKg.formatearKg()}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
