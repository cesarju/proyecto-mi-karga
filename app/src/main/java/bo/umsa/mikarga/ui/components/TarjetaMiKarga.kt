package bo.umsa.mikarga.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import bo.umsa.mikarga.ui.theme.Dimens
import bo.umsa.mikarga.ui.theme.MiKargaTheme

/**
 * Tarjeta base de MiKarga: superficie blanca, esquinas redondeadas, borde fino y sin sombra.
 * Si [alPulsar] no es nulo la tarjeta es clicable; [acento] dibuja una franja lateral de color.
 */
@Composable
fun TarjetaMiKarga(
    modifier: Modifier = Modifier,
    alPulsar: (() -> Unit)? = null,
    acento: Color? = null,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    val colores = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val borde = BorderStroke(Dimens.Borde, MaterialTheme.colorScheme.outlineVariant)
    val interior: @Composable ColumnScope.() -> Unit = {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            if (acento != null) {
                Box(modifier = Modifier.width(Dimens.Xs).fillMaxHeight().background(acento))
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(Dimens.S),
                modifier = Modifier.weight(1f).padding(Dimens.M),
            ) { contenido() }
        }
    }
    if (alPulsar != null) {
        Card(
            onClick = alPulsar,
            modifier = modifier,
            shape = MaterialTheme.shapes.medium,
            colors = colores,
            border = borde,
            content = interior,
        )
    } else {
        Card(
            modifier = modifier,
            shape = MaterialTheme.shapes.medium,
            colors = colores,
            border = borde,
            content = interior,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TarjetaMiKargaPreview() {
    MiKargaTheme {
        TarjetaMiKarga(modifier = Modifier.padding(Dimens.M), alPulsar = {}) {
            Text("Pedido #1024", style = MaterialTheme.typography.titleMedium)
            ChipEstado("Aprobado", TonoEstado.INFO)
        }
    }
}
