package bo.umsa.mikarga.ui.screens.pedidos

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.domain.model.EstadoPedido
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.ui.common.EstadoPedidoChip
import bo.umsa.mikarga.ui.common.formatearFecha
import bo.umsa.mikarga.ui.screens.common.ConfirmarDialogo
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold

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

    SeccionScaffold(if (esTienda) "Mis pedidos" else "Pedidos", alVolver) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, estado.mensaje, viewModel::consumirMensaje)
            if (esTienda) {
                Button(
                    onClick = viewModel::abrirCrear,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) { Text("Nuevo pedido") }
            } else {
                FiltrosPedidos(estado.filtro, viewModel::cambiarFiltro)
            }
            if (estado.cargando) {
                CircularProgressIndicator(modifier = Modifier.padding(24.dp))
            } else if (visibles.isEmpty()) {
                EstadoVacio(
                    titulo = "No hay pedidos",
                    descripcion = "Los pedidos apareceran aqui cuando la tienda los solicite.",
                    icono = Icons.Outlined.ReceiptLong,
                    textoAccion = if (esTienda) "Nuevo pedido" else null,
                    alAccion = if (esTienda) viewModel::abrirCrear else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(visibles, key = { it.id }) { pedido ->
                        PedidoItem(
                            pedido = pedido,
                            nombreTienda =
                                estado.establecimientos.firstOrNull { it.id == pedido.storeId }?.nombre
                                    ?: "Tienda",
                            esTienda = esTienda,
                            alAjustar = { viewModel.abrirAjustar(pedido) },
                            alAprobar = { viewModel.solicitarAprobacion(pedido) },
                        )
                    }
                }
            }
        }
    }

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
            titulo = "Aprobar pedido",
            mensaje = "El pedido ${pedido.id} podra agruparse en una carga.",
            alConfirmar = viewModel::confirmarAprobacion,
            alCancelar = viewModel::cancelarAprobacion,
            textoConfirmar = "Aprobar",
        )
    }
}

@Composable
private fun FiltrosPedidos(
    filtro: EstadoPedido?,
    alCambiar: (EstadoPedido?) -> Unit,
) {
    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        FilterChip(
            selected = filtro == null,
            onClick = { alCambiar(null) },
            label = { Text("Todos") },
        )
        EstadoPedido.entries.forEach { estado ->
            FilterChip(
                selected = filtro == estado,
                onClick = { alCambiar(estado) },
                label = { Text(estado.etiqueta) },
                modifier = Modifier.padding(start = 6.dp),
            )
        }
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
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (esTienda) "Pedido ${pedido.id.take(LAST_ID)}" else nombreTienda,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                EstadoPedidoChip(pedido.estado)
            }
            Text("Creado: ${pedido.creadoEnEpochSegundos.formatearFecha()}")
            pedido.items.forEach { item ->
                Text("${item.nombreProducto} x ${item.cantidad}", style = MaterialTheme.typography.bodySmall)
            }
            if (!esTienda && pedido.estado == EstadoPedido.SOLICITUD) {
                Row(modifier = Modifier.padding(top = 8.dp)) {
                    TextButton(onClick = alAjustar) { Text("Ajustar cantidades") }
                    TextButton(onClick = alAprobar) { Text("Aprobar") }
                }
            }
        }
    }
}

private const val LAST_ID = 8
