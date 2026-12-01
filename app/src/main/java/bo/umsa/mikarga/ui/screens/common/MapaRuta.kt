package bo.umsa.mikarga.ui.screens.common

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.BuildConfig
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.ui.theme.AzulAcero
import bo.umsa.mikarga.ui.theme.AzulMedianoche
import bo.umsa.mikarga.ui.theme.Turquesa
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.PatternItem
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState

/**
 * Mapa de una ruta: planta, paradas numeradas, polyline principal, trazado
 * hacia la siguiente parada y alternativa punteada. Sin clave de Maps muestra
 * el resumen en texto para que la demo siga siendo usable. Con [ocuparTodo] el
 * mapa llena el espacio disponible (recorrido a pantalla completa).
 */
@Composable
fun MapaRuta(
    ruta: Ruta,
    modifier: Modifier = Modifier,
    posicionVehiculo: Coordenada? = null,
    trazadoSiguiente: List<Coordenada> = emptyList(),
    alternativa: Ruta? = null,
    ocuparTodo: Boolean = false,
) {
    if (BuildConfig.MAPS_API_KEY.isBlank()) {
        ResumenSinMapa(ruta, modifier)
        return
    }
    val foco = posicionVehiculo ?: ruta.planta
    val estadoCamara =
        rememberCameraPositionState {
            position = CameraPosition.fromLatLngZoom(foco.aLatLng(), ZOOM_RUTA)
        }
    LaunchedEffect(foco.latitud, foco.longitud) {
        estadoCamara.animate(CameraUpdateFactory.newLatLngZoom(foco.aLatLng(), ZOOM_RUTA))
    }
    Column(modifier = modifier) {
        GoogleMap(
            modifier =
                if (ocuparTodo) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier.fillMaxWidth().height(ALTO_MAPA).padding(top = 8.dp)
                },
            cameraPositionState = estadoCamara,
        ) {
            Marker(
                state = rememberMarkerState(position = ruta.planta.aLatLng()),
                title = "Planta de origen",
            )
            ruta.paradas.forEach { parada ->
                Marker(
                    state = rememberMarkerState(position = parada.coordenada.aLatLng()),
                    title = "${parada.orden}. ${parada.nombre}",
                    snippet = parada.direccion,
                    icon = BitmapDescriptorFactory.fromBitmap(iconoNumerado(parada.orden)),
                )
            }
            if (posicionVehiculo != null) {
                Marker(
                    state = rememberMarkerState(position = posicionVehiculo.aLatLng()),
                    title = "Mi ubicación (GPS)",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE),
                )
            }
            Polyline(
                points = ruta.trazado.map { it.aLatLng() },
                color = AzulMedianoche,
                width = 6f,
            )
            if (trazadoSiguiente.size > 1) {
                Polyline(
                    points = trazadoSiguiente.map { it.aLatLng() },
                    color = Turquesa,
                    width = 8f,
                )
            }
            if (alternativa != null) {
                Polyline(
                    points = alternativa.trazado.map { it.aLatLng() },
                    color = AzulAcero,
                    width = 6f,
                    pattern = listOf(PatternItem(TIPO_DASH, 20f), PatternItem(TIPO_GAP, 20f)),
                )
            }
        }
    }
}

@Composable
private fun ResumenSinMapa(
    ruta: Ruta,
    modifier: Modifier,
) {
    Column(modifier = modifier.padding(vertical = 8.dp)) {
        Text(
            text = "Sin clave de Google Maps: se muestra el orden de visita en texto.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ruta.paradas.forEach { parada ->
            Text(
                text = "${parada.orden}. ${parada.nombre} · ${parada.direccion}",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private fun Coordenada.aLatLng(): LatLng = LatLng(latitud, longitud)

private fun iconoNumerado(numero: Int): Bitmap {
    val tamano = 64
    val bitmap = Bitmap.createBitmap(tamano, tamano, Bitmap.Config.ARGB_8888)
    val lienzo = Canvas(bitmap)
    val fondo =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AzulMedianoche.toArgb()
        }
    lienzo.drawCircle(tamano / 2f, tamano / 2f, tamano / 2f - 2f, fondo)
    val texto =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 32f
            textAlign = Paint.Align.CENTER
        }
    lienzo.drawText(numero.toString(), tamano / 2f, tamano / 2f + 10f, texto)
    return bitmap
}

private const val ZOOM_RUTA = 13f
private const val TIPO_DASH = 0
private const val TIPO_GAP = 1
private val ALTO_MAPA = 260.dp
