package bo.umsa.mikarga.ui.screens.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.BuildConfig
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState

/**
 * Selector de ubicacion con Google Maps Compose. Tocar el mapa coloca el
 * marcador. Sin clave de Maps se usan los campos manuales de lat/lng.
 */
@Composable
fun UbicacionSelector(
    latitud: Double,
    longitud: Double,
    alElegir: (Double, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (BuildConfig.MAPS_API_KEY.isBlank()) {
        Text(
            text = "Sin clave de Google Maps: escribe la latitud y longitud en los campos del formulario.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 8.dp),
        )
        return
    }
    val posicion = LatLng(latitud, longitud)
    val estadoCamara =
        rememberCameraPositionState {
            position = CameraPosition.fromLatLngZoom(posicion, ZOOM_INICIAL)
        }
    val estadoMarcador = rememberMarkerState(position = posicion)

    LaunchedEffect(latitud, longitud) {
        estadoMarcador.position = LatLng(latitud, longitud)
        estadoCamara.animate(CameraUpdateFactory.newLatLngZoom(LatLng(latitud, longitud), ZOOM_INICIAL))
    }

    Column(modifier = modifier) {
        Text(
            text = "Toca el mapa para colocar el marcador del establecimiento.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GoogleMap(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .padding(top = 8.dp),
            cameraPositionState = estadoCamara,
            onMapClick = { punto -> alElegir(punto.latitude, punto.longitude) },
        ) {
            Marker(
                state = estadoMarcador,
                title = "Ubicacion del establecimiento",
            )
        }
    }
}

private const val ZOOM_INICIAL = 15f
