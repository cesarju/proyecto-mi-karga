package bo.umsa.mikarga.ui.screens.cargas

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.R
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.reglas.CalculadoraPeso
import bo.umsa.mikarga.ui.common.EstadoCargaChip
import bo.umsa.mikarga.ui.common.formatearFecha
import bo.umsa.mikarga.ui.common.tono
import bo.umsa.mikarga.ui.components.CargandoCentrado
import bo.umsa.mikarga.ui.components.FiltrosChips
import bo.umsa.mikarga.ui.components.TarjetaLista
import bo.umsa.mikarga.ui.screens.common.ConfirmarDialogo
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold
import bo.umsa.mikarga.ui.theme.Dimens

/** Lista de cargas con filtro y acceso al detalle. */
@Composable
fun CargasScreen(
    alVolver: () -> Unit,
    viewModel: CargasViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.inicializar() }
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val visibles = estado.cargas.filter { estado.filtro == null || it.estado == estado.filtro }
    val errorEnLinea = !estado.cargando && estado.error != null && estado.cargas.isEmpty()

    SeccionScaffold(
        titulo = stringResource(R.string.cargas_titulo),
        alVolver = alVolver,
        botonFlotante = {
            ExtendedFloatingActionButton(
                onClick = viewModel::abrirCrear,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.cargas_nueva)) },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(if (errorEnLinea) null else estado.error, estado.mensaje, viewModel::consumirMensaje)
            FiltrosChips(
                opciones = EstadoCarga.entries,
                seleccionada = estado.filtro,
                etiqueta = { it.etiqueta },
                textoTodos = stringResource(R.string.cargas_filtro_todas),
                alCambiar = viewModel::cambiarFiltro,
            )
            when {
                estado.cargando -> CargandoCentrado(stringResource(R.string.lista_cargando))

                errorEnLinea ->
                    EstadoVacio(
                        titulo = stringResource(R.string.cargas_error_titulo),
                        descripcion = estado.error.orEmpty().ifBlank { stringResource(R.string.lista_error_detalle) },
                        icono = Icons.Outlined.ErrorOutline,
                        textoAccion = stringResource(R.string.accion_reintentar),
                        alAccion = viewModel::cargar,
                        modifier = Modifier.fillMaxWidth(),
                    )

                visibles.isEmpty() ->
                    EstadoVacio(
                        titulo = stringResource(R.string.cargas_vacio_titulo),
                        descripcion = stringResource(R.string.cargas_vacio_detalle),
                        icono = Icons.Outlined.LocalShipping,
                        textoAccion = stringResource(R.string.cargas_nueva),
                        alAccion = viewModel::abrirCrear,
                        modifier = Modifier.fillMaxWidth(),
                    )

                else ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding =
                            PaddingValues(start = Dimens.M, end = Dimens.M, top = Dimens.S, bottom = Dimens.Xxl * 2),
                        verticalArrangement = Arrangement.spacedBy(Dimens.S + Dimens.Xs),
                    ) {
                        items(visibles, key = { it.id }) { carga ->
                            CargaItem(
                                carga = carga,
                                estado = estado,
                                alAbrir = { viewModel.abrirDetalle(carga.id) },
                            )
                        }
                    }
            }
        }
    }

    if (estado.formulario != null) {
        CrearCargaDialog(
            estado = estado,
            alAlternarPedido = viewModel::alternarPedido,
            alSeleccionarVehiculo = viewModel::seleccionarVehiculo,
            alSeleccionarConductor = viewModel::seleccionarConductor,
            pesoKg = viewModel.pesoFormulario(),
            capacidadKg = viewModel.capacidadFormulario(),
            guardando = estado.guardando,
            alGuardar = viewModel::guardar,
            alCerrar = viewModel::cerrarFormulario,
        )
    }
    val detalle = estado.detalle
    if (detalle != null) {
        CargaDetalleDialog(
            carga = detalle,
            estado = estado,
            pesoKg = viewModel.pesoDetalle(),
            capacidadKg = viewModel.capacidadDetalle(),
            destinos = viewModel.destinosDetalle(),
            alCambiarEstado = viewModel::solicitarCambioEstado,
            alCerrar = viewModel::cerrarDetalle,
        )
    }
    estado.confirmacion?.let { confirmacion ->
        ConfirmarDialogo(
            titulo = stringResource(R.string.cargas_cambiar_estado_titulo),
            mensaje = stringResource(R.string.cargas_cambiar_estado_mensaje, confirmacion.destino.etiqueta.lowercase()),
            alConfirmar = viewModel::confirmarCambioEstado,
            alCancelar = viewModel::cancelarCambioEstado,
            textoConfirmar = stringResource(R.string.accion_confirmar),
        )
    }
}

@Composable
private fun CargaItem(
    carga: Carga,
    estado: CargasUiState,
    alAbrir: () -> Unit,
) {
    val peso =
        CalculadoraPeso.pesoPedidos(
            estado.pedidos.filter { it.id in carga.pedidoIds },
            estado.productos,
        )
    val capacidad = estado.vehiculos.firstOrNull { it.id == carga.vehiculoId }?.capacidadKg ?: 0.0
    val conductor =
        estado.conductores.firstOrNull { it.id == carga.conductorId }?.nombre
            ?: stringResource(R.string.cargas_sin_asignar)
    TarjetaLista(
        titulo = stringResource(R.string.cargas_carga, carga.id.take(LAST_ID)),
        subtitulo = stringResource(R.string.cargas_creada, carga.creadaEnEpochSegundos.formatearFecha()),
        tono = carga.estado.tono(),
        icono = Icons.Outlined.Work,
        chip = { EstadoCargaChip(carga.estado) },
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.S),
        ) {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(Dimens.M + Dimens.S),
            )
            Text(
                text = stringResource(R.string.cargas_conductor, conductor),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        BarraProgreso(peso, capacidad)
        TextButton(onClick = alAbrir) { Text(stringResource(R.string.cargas_ver_detalle)) }
    }
}

private const val LAST_ID = 8
