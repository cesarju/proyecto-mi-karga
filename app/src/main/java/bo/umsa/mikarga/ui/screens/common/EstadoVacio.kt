package bo.umsa.mikarga.ui.screens.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Estado vacio animado, con accion opcional. */
@Composable
fun EstadoVacio(
    titulo: String,
    descripcion: String,
    modifier: Modifier = Modifier,
    icono: ImageVector = Icons.Outlined.Inbox,
    textoAccion: String? = null,
    alAccion: (() -> Unit)? = null,
) {
    AnimatedVisibility(
        visible = true,
        enter =
            fadeIn(animationSpec = tween(DURACION_MS)) +
                slideInVertically(
                    animationSpec = tween(DURACION_MS),
                    initialOffsetY = { it / OFFSET },
                ),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(text = titulo, style = MaterialTheme.typography.titleMedium)
            Text(
                text = descripcion,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (textoAccion != null && alAccion != null) {
                Button(onClick = alAccion, modifier = Modifier.padding(top = 8.dp)) {
                    Text(textoAccion)
                }
            }
        }
    }
}

private const val DURACION_MS = 300
private const val OFFSET = 2
