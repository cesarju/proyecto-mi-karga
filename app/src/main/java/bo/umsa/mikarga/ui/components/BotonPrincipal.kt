package bo.umsa.mikarga.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import bo.umsa.mikarga.ui.theme.Dimens
import bo.umsa.mikarga.ui.theme.MiKargaTheme

/**
 * Boton principal de ancho completo y 56dp de alto, para la accion clave de cada pantalla.
 * Mientras [cargando] es verdadero queda deshabilitado y muestra un indicador de progreso.
 */
@Composable
fun BotonPrincipal(
    texto: String,
    alPulsar: () -> Unit,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    habilitado: Boolean = true,
    cargando: Boolean = false,
) {
    Button(
        onClick = alPulsar,
        enabled = habilitado && !cargando,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth().heightIn(min = Dimens.AltoBoton),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.S),
        ) {
            if (cargando) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.Icono),
                    strokeWidth = Dimens.Trazo,
                    color = LocalContentColor.current,
                )
            } else if (icono != null) {
                Icon(imageVector = icono, contentDescription = null, modifier = Modifier.size(Dimens.Icono))
            }
            Text(text = texto, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BotonPrincipalPreview() {
    MiKargaTheme {
        BotonPrincipal(texto = "Iniciar recorrido", alPulsar = {})
    }
}
