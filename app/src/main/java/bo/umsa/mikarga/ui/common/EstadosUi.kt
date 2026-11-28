package bo.umsa.mikarga.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EstadoVehiculo

/** Chip de color para el estado del pedido. */
@Composable
fun EstadoPedidoChip(
    estado: EstadoPedido,
    modifier: Modifier = Modifier,
) {
    val colors =
        when (estado) {
            EstadoPedido.SOLICITUD ->
                MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer

            EstadoPedido.APROBADO ->
                MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer

            EstadoPedido.RECHAZADO ->
                MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer

            EstadoPedido.ENTREGADO, EstadoPedido.RECIBIDO ->
                MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary

            EstadoPedido.ENTREGADO_PARCIAL ->
                MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer

            EstadoPedido.ENTREGADO_FALLIDO ->
                MaterialTheme.colorScheme.error to MaterialTheme.colorScheme.onError
        }
    ChipTexto(estado.etiqueta, colors, modifier)
}

/** Chip de color para el estado de la carga. */
@Composable
fun EstadoCargaChip(
    estado: EstadoCarga,
    modifier: Modifier = Modifier,
) {
    val colors =
        when (estado) {
            EstadoCarga.PENDING ->
                MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer

            EstadoCarga.PREPARED, EstadoCarga.IN_TRANSIT ->
                MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer

            EstadoCarga.ASSIGNED ->
                MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer

            EstadoCarga.COMPLETED ->
                MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary

            EstadoCarga.CANCELLED ->
                MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        }
    ChipTexto(estado.etiqueta, colors, modifier)
}

/** Chip de color para el estado del vehiculo. */
@Composable
fun EstadoVehiculoChip(
    estado: EstadoVehiculo,
    modifier: Modifier = Modifier,
) {
    val colors =
        when (estado) {
            EstadoVehiculo.DISPONIBLE ->
                MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer

            EstadoVehiculo.ASIGNADO ->
                MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer

            EstadoVehiculo.FUERA_DE_SERVICIO ->
                MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        }
    ChipTexto(estado.etiqueta, colors, modifier)
}

/** Chip para activo / inactivo en catalogos. */
@Composable
fun EstadoActivoChip(
    activo: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors =
        if (activo) {
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        }
    ChipTexto(if (activo) "Activo" else "Inactivo", colors, modifier)
}

@Composable
private fun ChipTexto(
    texto: String,
    colores: Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color>,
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
