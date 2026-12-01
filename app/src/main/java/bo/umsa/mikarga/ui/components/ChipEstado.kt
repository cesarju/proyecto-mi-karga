package bo.umsa.mikarga.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import bo.umsa.mikarga.ui.theme.Dimens
import bo.umsa.mikarga.ui.theme.MiKargaTheme

/** Chip en forma de pildora para mostrar el estado de un pedido, carga u otro elemento. */
@Composable
fun ChipEstado(
    texto: String,
    tono: TonoEstado,
    modifier: Modifier = Modifier,
) {
    val esquema = MaterialTheme.colorScheme
    val (fondo, contenido) =
        when (tono) {
            TonoEstado.NEUTRO -> esquema.secondaryContainer to esquema.onSecondaryContainer
            TonoEstado.INFO -> esquema.primaryContainer to esquema.onPrimaryContainer
            TonoEstado.EXITO -> esquema.tertiaryContainer to esquema.onTertiaryContainer
            TonoEstado.ERROR -> esquema.errorContainer to esquema.onErrorContainer
            TonoEstado.DESTACADO -> esquema.primary to esquema.onPrimary
            TonoEstado.PELIGRO -> esquema.error to esquema.onError
            TonoEstado.INACTIVO -> esquema.surfaceVariant to esquema.onSurfaceVariant
        }
    Surface(
        color = fondo,
        contentColor = contenido,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier,
    ) {
        Text(
            text = texto,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = Dimens.S + Dimens.Xs, vertical = Dimens.Xs),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ChipEstadoPreview() {
    MiKargaTheme {
        Column(
            verticalArrangement = Arrangement.spacedBy(Dimens.S),
            modifier = Modifier.padding(Dimens.M),
        ) {
            TonoEstado.entries.forEach { ChipEstado(it.name, it) }
        }
    }
}
