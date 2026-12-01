package bo.umsa.mikarga.ui.screens.pedidos

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.R
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.ui.common.EstadoPedidoChip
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

/** Pedidos de logistica o historial de la tienda segun `esTienda`. */
@Composable
fun PedidosScreen(
    alVolver: () -> Unit,
    storeId: String?,
    esTienda: Boolean,
    viewModel: PedidosViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.inicializar(storeId, esTienda) }
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val visibles = estado.pedidos.filter { estado.filtro == null || it.estado == estado.filtro }
    val errorEnLinea = !estado.cargando && estado.error != null && estado.pedidos.isEmpty()

    SeccionScaffold(
        titulo = stringResource(if (esTienda) R.string.pedidos_titulo_tienda else R.string.pedidos_titulo),
        alVolver = alVolver,
        botonFlotante =
            if (esTienda) {
                {
                    ExtendedFloatingActionButton(
                        onClick = viewModel::abrirCrear,
                        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.pedidos_nuevo)) },
                    )
                }
            } else {
                null
            },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(if (errorEnLinea) null else estado.error, estado.mensaje, viewModel::consumirMensaje)
            if (!esTienda) {
                FiltrosChips(
                    opciones = EstadoPedido.entries,
                    seleccionada = estado.filtro,
                    etiqueta = { it.etiqueta },
                    textoTodos = stringResource(R.string.pedidos_filtro_todos),
                    alCambiar = viewModel::cambiarFiltro,
                )
            }
            CuerpoPedidos(estado, visibles, esTienda, errorEnLinea, viewModel)
        }
    }

    PedidosDialogos(estado, viewModel)
}

@Composable
private fun CuerpoPedidos(
    estado: PedidosUiState,
    visibles: List<Pedido>,
    esTienda: Boolean,
    errorEnLinea: Boolean,
    viewModel: PedidosViewModel,
) {
    when {
        estado.cargando -> CargandoCentrado(stringResource(R.string.lista_cargando))

        errorEnLinea ->
            EstadoVacio(
                titulo = stringResource(R.string.pedidos_error_titulo),
                descripcion = estado.error.orEmpty().ifBlank { stringResource(R.string.lista_error_detalle) },
                icono = Icons.Outlined.ErrorOutline,
                textoAccion = stringResource(R.string.accion_reintentar),
                alAccion = viewModel::cargar,
                modifier = Modifier.fillMaxWidth(),
            )

        visibles.isEmpty() ->
            EstadoVacio(
                titulo = stringResource(R.string.pedidos_vacio_titulo),
                descripcion = stringResource(R.string.pedidos_vacio_detalle),
                icono = Icons.Outlined.ReceiptLong,
                textoAccion = if (esTienda) stringResource(R.string.pedidos_nuevo) else null,
                alAccion = if (esTienda) viewModel::abrirCrear else null,
                modifier = Modifier.fillMaxWidth(),
            )

        else ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(start = Dimens.M, end = Dimens.M, top = Dimens.S, bottom = Dimens.Xxl * 2),
                verticalArrangement = Arrangement.spacedBy(Dimens.S + Dimens.Xs),
            ) {
                items(visibles, key = { it.id }) { pedido ->
                    PedidoItem(
                        pedido = pedido,
                        nombreTienda =
                            estado.establecimientos.firstOrNull { it.id == pedido.storeId }?.nombre
                                ?: stringResource(R.string.pedidos_tienda_generica),
                        esTienda = esTienda,
                        alAjustar = { viewModel.abrirAjustar(pedido) },
                        alAprobar = { viewModel.solicitarAprobacion(pedido) },
                    )
                }
            }
    }
}

@Composable
private fun PedidosDialogos(
    estado: PedidosUiState,
    viewModel: PedidosViewModel,
) {
    if (estado.formularioAbierto) {
        PedidoDialog(
            productos = estado.productos.filter { it.activo },
            cantidades = estado.cantidadesNuevas,
            guardando = estado.guardando,
            alCambiarCantidad = viewModel::cambiarCantidadNueva,
            alGuardar = viewModel::guardarNuevo,
            alCerrar = viewModel::cerrarFormulario,
        )
    }
    estado.editandoId?.let { id ->
        AjustarPedidoDialog(
            pedido = estado.pedidos.firstOrNull { it.id == id },
            cantidades = estado.cantidadesEdicion,
            alCambiarCantidad = viewModel::cambiarCantidadEdicion,
            alGuardar = viewModel::guardarAjustes,
            alCerrar = viewModel::cerrarFormulario,
        )
    }
    estado.aprobacionPendiente?.let { pedido ->
        ConfirmarDialogo(
            titulo = stringResource(R.string.pedidos_aprobar_titulo),
            mensaje = stringResource(R.string.pedidos_aprobar_mensaje, pedido.id),
            alConfirmar = viewModel::confirmarAprobacion,
            alCancelar = viewModel::cancelarAprobacion,
            textoConfirmar = stringResource(R.string.pedidos_aprobar),
        )
    }
}

@Composable
private fun PedidoItem(
    pedido: Pedido,
    nombreTienda: String,
    esTienda: Boolean,
    alAjustar: () -> Unit,
    alAprobar: () -> Unit,
) {
    TarjetaLista(
        titulo = if (esTienda) stringResource(R.string.pedidos_pedido, pedido.id.take(LAST_ID)) else nombreTienda,
        subtitulo = stringResource(R.string.pedidos_creado, pedido.creadoEnEpochSegundos.formatearFecha()),
        tono = pedido.estado.tono(),
        icono = Icons.Outlined.ReceiptLong,
        chip = { EstadoPedidoChip(pedido.estado) },
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        pedido.items.take(MAX_ITEMS_VISIBLES).forEach { item ->
            Text(
                text = stringResource(R.string.pedidos_item_cantidad, item.nombreProducto, item.cantidad),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        val restantes = pedido.items.size - MAX_ITEMS_VISIBLES
        if (restantes > 0) {
            Text(
                text = stringResource(R.string.pedidos_mas_items, restantes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!esTienda && pedido.estado == EstadoPedido.SOLICITUD) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.S),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TextButton(onClick = alAjustar) { Text(stringResource(R.string.pedidos_ajustar)) }
                Button(onClick = alAprobar) { Text(stringResource(R.string.pedidos_aprobar)) }
            }
        }
    }
}

private const val LAST_ID = 8
private const val MAX_ITEMS_VISIBLES = 3
