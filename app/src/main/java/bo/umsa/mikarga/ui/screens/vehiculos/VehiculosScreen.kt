package bo.umsa.mikarga.ui.screens.vehiculos

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.R
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.Vehiculo
import bo.umsa.mikarga.ui.common.EstadoVehiculoChip
import bo.umsa.mikarga.ui.common.formatearKg
import bo.umsa.mikarga.ui.common.tono
import bo.umsa.mikarga.ui.components.CargandoCentrado
import bo.umsa.mikarga.ui.components.TarjetaLista
import bo.umsa.mikarga.ui.screens.common.ConfirmarDialogo
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold
import bo.umsa.mikarga.ui.theme.Dimens

/** Catalogo de vehiculos; solo quien puede gestionar ve las acciones de edicion. */
@Composable
fun VehiculosScreen(
    alVolver: () -> Unit,
    puedeGestionar: Boolean,
    viewModel: VehiculosViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val errorEnLinea = !estado.cargando && estado.error != null && estado.vehiculos.isEmpty()

    SeccionScaffold(
        titulo = stringResource(R.string.vehiculos_titulo),
        alVolver = alVolver,
        botonFlotante =
            if (puedeGestionar) {
                {
                    ExtendedFloatingActionButton(
                        onClick = viewModel::abrirCrear,
                        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.vehiculos_nuevo)) },
                    )
                }
            } else {
                null
            },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(if (errorEnLinea) null else estado.error, estado.mensaje, viewModel::consumirMensaje)
            when {
                estado.cargando -> CargandoCentrado(stringResource(R.string.lista_cargando))

                errorEnLinea ->
                    EstadoVacio(
                        titulo = stringResource(R.string.vehiculos_error_titulo),
                        descripcion = estado.error.orEmpty().ifBlank { stringResource(R.string.lista_error_detalle) },
                        icono = Icons.Outlined.ErrorOutline,
                        textoAccion = stringResource(R.string.accion_reintentar),
                        alAccion = viewModel::cargar,
                        modifier = Modifier.fillMaxWidth(),
                    )

                estado.vehiculos.isEmpty() ->
                    EstadoVacio(
                        titulo = stringResource(R.string.vehiculos_vacio_titulo),
                        descripcion = stringResource(R.string.vehiculos_vacio_detalle),
                        icono = Icons.Outlined.LocalShipping,
                        textoAccion = if (puedeGestionar) stringResource(R.string.vehiculos_nuevo) else null,
                        alAccion = if (puedeGestionar) viewModel::abrirCrear else null,
                        modifier = Modifier.fillMaxWidth(),
                    )

                else ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding =
                            PaddingValues(start = Dimens.M, end = Dimens.M, top = Dimens.S, bottom = Dimens.Xxl * 2),
                        verticalArrangement = Arrangement.spacedBy(Dimens.S + Dimens.Xs),
                    ) {
                        items(estado.vehiculos, key = { it.id }) { vehiculo ->
                            VehiculoItem(
                                vehiculo = vehiculo,
                                puedeGestionar = puedeGestionar,
                                alEditar = { viewModel.abrirEditar(vehiculo) },
                                alCambiarEstado = { viewModel.solicitarCambioEstado(vehiculo, it) },
                            )
                        }
                    }
            }
        }
    }

    estado.formulario?.let { formulario ->
        VehiculoDialog(
            formulario = formulario,
            error = estado.errorFormulario,
            guardando = estado.guardando,
            alCambiarPlaca = viewModel::cambiarPlaca,
            alCambiarModelo = viewModel::cambiarModelo,
            alCambiarCapacidad = viewModel::cambiarCapacidad,
            alCambiarEstado = viewModel::cambiarEstadoFormulario,
            alGuardar = viewModel::guardar,
            alCerrar = viewModel::cerrarFormulario,
        )
    }
    estado.confirmacion?.let { confirmacion ->
        ConfirmarDialogo(
            titulo = stringResource(R.string.vehiculos_cambiar_titulo),
            mensaje =
                stringResource(
                    R.string.vehiculos_cambiar_mensaje,
                    confirmacion.vehiculo.placa,
                    confirmacion.estado.etiqueta.lowercase(),
                ),
            alConfirmar = viewModel::confirmarCambioEstado,
            alCancelar = viewModel::cancelarCambioEstado,
            textoConfirmar = stringResource(R.string.accion_cambiar),
        )
    }
}

@Composable
private fun VehiculoItem(
    vehiculo: Vehiculo,
    puedeGestionar: Boolean,
    alEditar: () -> Unit,
    alCambiarEstado: (EstadoVehiculo) -> Unit,
) {
    TarjetaLista(
        titulo = vehiculo.placa,
        subtitulo = vehiculo.modelo,
        tono = vehiculo.estado.tono(),
        icono = Icons.Outlined.LocalShipping,
        chip = { EstadoVehiculoChip(vehiculo.estado) },
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Text(
            text = stringResource(R.string.vehiculos_capacidad, vehiculo.capacidadKg.formatearKg()),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (puedeGestionar) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.S),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                TextButton(onClick = alEditar) { Text(stringResource(R.string.accion_editar)) }
                EstadoVehiculo.entries
                    .filter { it != vehiculo.estado }
                    .forEach { estado ->
                        TextButton(onClick = { alCambiarEstado(estado) }) { Text(estado.etiqueta) }
                    }
            }
        }
    }
}
