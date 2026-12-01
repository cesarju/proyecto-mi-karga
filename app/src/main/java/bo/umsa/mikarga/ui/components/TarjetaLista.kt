package bo.umsa.mikarga.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import bo.umsa.mikarga.ui.theme.Dimens
import bo.umsa.mikarga.ui.theme.MiKargaTheme

/**
 * Tarjeta de elemento de lista: franja lateral e icono tonal segun el [tono] del estado,
 * titulo, subtitulo opcional, chip de estado y contenido libre debajo.
 */
@Composable
fun TarjetaLista(
    titulo: String,
    tono: TonoEstado,
    icono: ImageVector,
    modifier: Modifier = Modifier,
    subtitulo: String? = null,
    chip: (@Composable () -> Unit)? = null,
    alPulsar: (() -> Unit)? = null,
    contenido: @Composable ColumnScope.() -> Unit = {},
) {
    val (fondo, sobreFondo) = tono.colores()
    TarjetaMiKarga(modifier = modifier, alPulsar = alPulsar, acento = tono.acento()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.M),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(Dimens.Xxl).background(fondo, CircleShape),
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = sobreFondo,
                    modifier = Modifier.size(Dimens.Icono),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitulo != null) {
                    Text(
                        text = subtitulo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            chip?.invoke()
        }
        contenido()
    }
}

@Preview(showBackground = true)
@Composable
private fun TarjetaListaPreview() {
    MiKargaTheme {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.S), modifier = Modifier.size(Dimens.Xxl * 8)) {
            TonoEstado.entries.take(3).forEach { tono ->
                TarjetaLista(
                    titulo = "Tienda Los Andes",
                    subtitulo = "30 nov 10:15",
                    tono = tono,
                    icono = Icons.Outlined.ReceiptLong,
                    chip = { ChipEstado(tono.name, tono) },
                )
            }
        }
    }
}
