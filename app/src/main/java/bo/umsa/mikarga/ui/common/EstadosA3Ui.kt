package bo.umsa.mikarga.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.SeveridadIncidencia

/** Chip de color para el resultado de una entrega. */
@Composable
fun ResultadoEntregaChip(
    resultado: ResultadoEntrega,
    modifier: Modifier = Modifier,
) {
    val colores =
        when (resultado) {
            ResultadoEntrega.COMPLETA ->
                MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary

            ResultadoEntrega.PARCIAL ->
                MaterialTheme.colorScheme.tertiaryContainer to
                    MaterialTheme.colorScheme.onTertiaryContainer

            ResultadoEntrega.FALLIDA ->
                MaterialTheme.colorScheme.error to MaterialTheme.colorScheme.onError
        }
    ChipA3(resultado.etiqueta, colores, modifier)
}

/** Chip de color para la severidad de una incidencia. */
@Composable
fun SeveridadIncidenciaChip(
    severidad: SeveridadIncidencia,
    modifier: Modifier = Modifier,
) {
    val colores =
        when (severidad) {
            SeveridadIncidencia.BAJA ->
                MaterialTheme.colorScheme.secondaryContainer to
                    MaterialTheme.colorScheme.onSecondaryContainer

            SeveridadIncidencia.MEDIA ->
                MaterialTheme.colorScheme.primaryContainer to
                    MaterialTheme.colorScheme.onPrimaryContainer

            SeveridadIncidencia.ALTA ->
                MaterialTheme.colorScheme.errorContainer to
                    MaterialTheme.colorScheme.onErrorContainer

            SeveridadIncidencia.CRITICA ->
                MaterialTheme.colorScheme.error to MaterialTheme.colorScheme.onError
        }
    ChipA3(severidad.etiqueta, colores, modifier)
}

@Composable
private fun ChipA3(
    texto: String,
    colores: Pair<Color, Color>,
    modifier: Modifier,
) {
    Surface(
        color = colores.first,
        shape = RoundedCornerShape(50),
        modifier = modifier,
    ) {
        Text(
            text = texto,
            color = colores.second,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
