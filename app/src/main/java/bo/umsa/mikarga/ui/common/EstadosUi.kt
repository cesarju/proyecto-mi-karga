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

/** Tono de color del estado de un pedido (chips y tarjetas). */
fun EstadoPedido.tono(): TonoEstado =
    when (this) {
        EstadoPedido.SOLICITUD -> TonoEstado.ADVERTENCIA
        EstadoPedido.APROBADO -> TonoEstado.INFO
        EstadoPedido.RECHAZADO -> TonoEstado.ERROR
        EstadoPedido.ENTREGADO -> TonoEstado.EXITO
        EstadoPedido.RECIBIDO -> TonoEstado.DESTACADO
        EstadoPedido.ENTREGADO_PARCIAL -> TonoEstado.ADVERTENCIA
        EstadoPedido.ENTREGADO_FALLIDO -> TonoEstado.PELIGRO
    }

/** Tono de color del estado de una carga. */
fun EstadoCarga.tono(): TonoEstado =
    when (this) {
        EstadoCarga.PENDING -> TonoEstado.ADVERTENCIA
        EstadoCarga.PREPARED, EstadoCarga.ASSIGNED -> TonoEstado.INFO
        EstadoCarga.IN_TRANSIT -> TonoEstado.EXITO
        EstadoCarga.COMPLETED -> TonoEstado.DESTACADO
        EstadoCarga.CANCELLED -> TonoEstado.ERROR
    }

/** Tono de color del estado de un vehiculo. */
fun EstadoVehiculo.tono(): TonoEstado =
    when (this) {
        EstadoVehiculo.DISPONIBLE -> TonoEstado.EXITO
        EstadoVehiculo.ASIGNADO -> TonoEstado.INFO
        EstadoVehiculo.FUERA_DE_SERVICIO -> TonoEstado.ERROR
    }

/** Tono de color del estado de una parada de la ruta. */
fun EstadoParada.tono(): TonoEstado =
    when (this) {
        EstadoParada.PENDIENTE -> TonoEstado.NEUTRO
        EstadoParada.EN_CURSO -> TonoEstado.INFO
        EstadoParada.ENTREGADA -> TonoEstado.EXITO
    }

/** Chip de color para el estado del pedido. */
@Composable
fun EstadoPedidoChip(
    estado: EstadoPedido,
    modifier: Modifier = Modifier,
) = ChipEstado(estado.etiqueta, estado.tono(), modifier)

/** Chip de color para el estado de la carga. */
@Composable
fun EstadoCargaChip(
    estado: EstadoCarga,
    modifier: Modifier = Modifier,
) = ChipEstado(estado.etiqueta, estado.tono(), modifier)

/** Chip de color para el estado del vehiculo. */
@Composable
fun EstadoVehiculoChip(
    estado: EstadoVehiculo,
    modifier: Modifier = Modifier,
) = ChipEstado(estado.etiqueta, estado.tono(), modifier)

/** Chip de color para el estado de una parada de la ruta. */
@Composable
fun EstadoParadaChip(
    estado: EstadoParada,
    modifier: Modifier = Modifier,
) = ChipEstado(estado.etiqueta(), estado.tono(), modifier)

/** Chip para activo / inactivo en catalogos. */
@Composable
fun EstadoActivoChip(
    activo: Boolean,
    modifier: Modifier = Modifier,
) = ChipEstado(
    texto = stringResource(if (activo) R.string.estado_activo else R.string.estado_inactivo),
    tono = if (activo) TonoEstado.INFO else TonoEstado.INACTIVO,
    modifier = modifier,
)
