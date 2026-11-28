package bo.umsa.mikarga.ui.screens.rutas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold

/** Pantalla explicativa del GPS y los permisos antes de iniciar el recorrido. */
@Composable
fun PermisoGpsScreen(
    alContinuar: () -> Unit,
    alVolver: () -> Unit,
) {
    SeccionScaffold("Ubicación y permisos", alVolver) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                "Antes de iniciar el recorrido",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                "Esta demo verifica el GPS y los permisos de ubicación de forma simulada. " +
                    "Durante un recorrido activo la app compartiría la posición del vehículo cada 30 segundos " +
                    "con logística, y solo mientras la carga esté en tránsito.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• GPS disponible: verificación simulada correcta.")
                    Text("• Permiso de ubicación: concedido en la simulación.")
                    Text("• El movimiento del vehículo se genera con un simulador local, sin servicios externos.")
                }
            }
            Button(onClick = alContinuar, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text("Continuar con ubicación simulada")
            }
        }
    }
}
