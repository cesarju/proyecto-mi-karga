package bo.umsa.mikarga.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import bo.umsa.mikarga.R
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.ui.components.ChipEstado
import bo.umsa.mikarga.ui.components.TonoEstado

/** Chip de color para el estado del pedido. */
@Composable
fun EstadoPedidoChip(
    estado: EstadoPedido,
    modifier: Modifier = Modifier,
) {
    val tono =
        when (estado) {
            EstadoPedido.SOLICITUD -> TonoEstado.NEUTRO
            EstadoPedido.APROBADO -> TonoEstado.INFO
            EstadoPedido.RECHAZADO -> TonoEstado.ERROR
            EstadoPedido.ENTREGADO, EstadoPedido.RECIBIDO -> TonoEstado.DESTACADO
            EstadoPedido.ENTREGADO_PARCIAL -> TonoEstado.EXITO
            EstadoPedido.ENTREGADO_FALLIDO -> TonoEstado.PELIGRO
        }
    ChipEstado(estado.etiqueta, tono, modifier)
}

/** Chip de color para el estado de la carga. */
@Composable
fun EstadoCargaChip(
    estado: EstadoCarga,
    modifier: Modifier = Modifier,
) {
    val tono =
        when (estado) {
            EstadoCarga.PENDING -> TonoEstado.NEUTRO
            EstadoCarga.PREPARED, EstadoCarga.IN_TRANSIT -> TonoEstado.EXITO
            EstadoCarga.ASSIGNED -> TonoEstado.INFO
            EstadoCarga.COMPLETED -> TonoEstado.DESTACADO
            EstadoCarga.CANCELLED -> TonoEstado.ERROR
        }
    ChipEstado(estado.etiqueta, tono, modifier)
}

/** Chip de color para el estado del vehiculo. */
@Composable
fun EstadoVehiculoChip(
    estado: EstadoVehiculo,
    modifier: Modifier = Modifier,
) {
    val tono =
        when (estado) {
            EstadoVehiculo.DISPONIBLE -> TonoEstado.INFO
            EstadoVehiculo.ASIGNADO -> TonoEstado.EXITO
            EstadoVehiculo.FUERA_DE_SERVICIO -> TonoEstado.ERROR
        }
    ChipEstado(estado.etiqueta, tono, modifier)
}

/** Chip para activo / inactivo en catalogos. */
@Composable
fun EstadoActivoChip(
    activo: Boolean,
    modifier: Modifier = Modifier,
) {
    ChipEstado(
        texto = stringResource(if (activo) R.string.estado_activo else R.string.estado_inactivo),
        tono = if (activo) TonoEstado.INFO else TonoEstado.INACTIVO,
        modifier = modifier,
    )
}

/** Chip de color para el estado de una parada de la ruta. */
@Composable
fun EstadoParadaChip(
    estado: EstadoParada,
    modifier: Modifier = Modifier,
) {
    val tono =
        when (estado) {
            EstadoParada.PENDIENTE -> TonoEstado.NEUTRO
            EstadoParada.EN_CURSO -> TonoEstado.INFO
            EstadoParada.ENTREGADA -> TonoEstado.EXITO
        }
    ChipEstado(estado.etiqueta(), tono, modifier)
}
