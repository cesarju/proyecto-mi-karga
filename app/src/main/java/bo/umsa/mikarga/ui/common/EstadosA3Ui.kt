package bo.umsa.mikarga.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.ui.components.ChipEstado
import bo.umsa.mikarga.ui.components.TonoEstado

/** Tono de color del resultado de una entrega. */
fun ResultadoEntrega.tono(): TonoEstado =
    when (this) {
        ResultadoEntrega.COMPLETA -> TonoEstado.EXITO
        ResultadoEntrega.PARCIAL -> TonoEstado.ADVERTENCIA
        ResultadoEntrega.FALLIDA -> TonoEstado.ERROR
    }

/** Tono de color de la severidad de una incidencia. */
fun SeveridadIncidencia.tono(): TonoEstado =
    when (this) {
        SeveridadIncidencia.BAJA -> TonoEstado.INFO
        SeveridadIncidencia.MEDIA -> TonoEstado.ADVERTENCIA
        SeveridadIncidencia.ALTA -> TonoEstado.ERROR
        SeveridadIncidencia.CRITICA -> TonoEstado.PELIGRO
    }

/** Chip de color para el resultado de una entrega. */
@Composable
fun ResultadoEntregaChip(
    resultado: ResultadoEntrega,
    modifier: Modifier = Modifier,
) = ChipEstado(resultado.etiqueta, resultado.tono(), modifier)

/** Chip de color para la severidad de una incidencia. */
@Composable
fun SeveridadIncidenciaChip(
    severidad: SeveridadIncidencia,
    modifier: Modifier = Modifier,
) = ChipEstado(severidad.etiqueta, severidad.tono(), modifier)
