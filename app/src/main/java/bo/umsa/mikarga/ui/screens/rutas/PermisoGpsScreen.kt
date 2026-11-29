package bo.umsa.mikarga.ui.screens.rutas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import bo.umsa.mikarga.domain.service.EstadoGps
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold

/** Pantalla explicativa de permisos y GPS antes de iniciar el recorrido. */
@Composable
fun PermisoGpsScreen(
    alContinuar: () -> Unit,
    alVolver: () -> Unit,
    estadoGps: EstadoGps = EstadoGps(true, true, true),
    alSolicitar: () -> Unit = {},
) {
    SeccionScaffold("Ubicacion y permisos", alVolver) { padding ->
        Column(
            modifier =
                Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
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
                "La app necesita acceso a la ubicacion y el GPS encendido. " +
                    "Durante el recorrido se comparte la posicion del vehiculo cada 30 segundos " +
                    "y solo mientras la carga este en transito.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (estadoGps.permisosConcedidos) {
                            "OK - Permiso de ubicacion concedido."
                        } else {
                            "PENDIENTE - Permiso de ubicacion no concedido."
                        },
                    )
                    Text(
                        if (estadoGps.gpsActivo) {
                            "OK - GPS activo."
                        } else {
                            "PENDIENTE - Activa el GPS del dispositivo."
                        },
                    )
                    Text(
                        if (estadoGps.segundoPlanoDisponible) {
                            "OK - Seguimiento en segundo plano disponible."
                        } else {
                            "PENDIENTE - Seguimiento en segundo plano no disponible."
                        },
                    )
                }
            }
            if (!estadoGps.permisosConcedidos) {
                Button(onClick = alSolicitar, modifier = Modifier.fillMaxWidth()) {
                    Text("Solicitar permisos de ubicacion")
                }
            }
            Button(
                onClick = alContinuar,
                enabled = estadoGps.listo,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Text("Continuar con la ubicacion verificada")
            }
        }
    }
}
