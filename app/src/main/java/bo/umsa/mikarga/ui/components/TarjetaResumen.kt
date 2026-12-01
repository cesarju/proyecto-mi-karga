package bo.umsa.mikarga.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import bo.umsa.mikarga.ui.theme.Dimens
import bo.umsa.mikarga.ui.theme.MiKargaTheme

/** Tarjeta con una cifra grande y su etiqueta, para resumenes de inicio. */
@Composable
fun TarjetaResumen(
    valor: String,
    etiqueta: String,
    icono: ImageVector,
    modifier: Modifier = Modifier,
    alPulsar: (() -> Unit)? = null,
) {
    TarjetaMiKarga(
        modifier = modifier.semantics(mergeDescendants = true) { },
        alPulsar = alPulsar,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(Dimens.Xxl)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(Dimens.Icono),
            )
        }
        Text(text = valor, style = MaterialTheme.typography.headlineMedium)
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TarjetaResumenPreview() {
    MiKargaTheme {
        TarjetaResumen(
            valor = "12",
            etiqueta = "Pedidos pendientes",
            icono = Icons.Outlined.ReceiptLong,
            modifier = Modifier.size(Dimens.Xxl * 4),
        )
    }
}
