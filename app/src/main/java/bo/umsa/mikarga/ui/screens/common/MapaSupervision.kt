package bo.umsa.mikarga.ui.screens.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.BuildConfig
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.ui.screens.supervision.ConductorSupervision
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState

/** Mapa con todos los conductores en recorrido activo. */
@Composable
fun MapaSupervision(
    conductores: List<ConductorSupervision>,
    seleccionadoId: String?,
    alSeleccionar: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (BuildConfig.MAPS_API_KEY.isBlank()) {
        Column(modifier = modifier.padding(vertical = 8.dp)) {
            Text(
                "Sin clave de Google Maps: conductores activos en la demo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            conductores.forEach { conductor ->
                val marca = if (conductor.conductorId == seleccionadoId) "★ " else ""
                Text(
                    "$marca${conductor.nombre} · ${conductor.siguiente?.nombre ?: "Sin paradas"} · " +
                        "ETA ${conductor.etaMinutos} min",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.clickable { alSeleccionar(conductor.conductorId) },
                )
            }
        }
        return
    }
    val foco = conductores.firstOrNull()?.posicion?.aLatLng() ?: LatLng(-16.4897, -68.1193)
    val estadoCamara =
        rememberCameraPositionState {
            position = CameraPosition.fromLatLngZoom(foco, ZOOM_SUPERVISION)
        }
    GoogleMap(
        modifier = modifier.fillMaxWidth().height(ALTO_MAPA).padding(top = 8.dp),
        cameraPositionState = estadoCamara,
    ) {
        conductores.forEach { conductor ->
            Polyline(
                points = conductor.ruta.trazado.map { it.aLatLng() },
                color =
                    androidx.compose.ui.graphics
                        .Color(0xFF2F5597),
                width = 4f,
            )
            Marker(
                state = rememberMarkerState(position = conductor.posicion.aLatLng()),
                title = if (conductor.conductorId == seleccionadoId) "${conductor.nombre} (seleccionado)" else conductor.nombre,
                snippet = "ETA ${conductor.etaMinutos} min",
                onClick = {
                    alSeleccionar(conductor.conductorId)
                    false
                },
            )
        }
    }
}

private fun Coordenada.aLatLng(): LatLng = LatLng(latitud, longitud)

private const val ZOOM_SUPERVISION = 12f
private val ALTO_MAPA = 280.dp
