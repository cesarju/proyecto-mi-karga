package bo.umsa.mikarga.ui.screens.recepcion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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

/** Pedidos entregados a la tienda, con confirmacion de recepcion. */
@Composable
fun RecepcionScreen(
    storeId: String,
    alVolver: () -> Unit,
    viewModel: RecepcionViewModel = hiltViewModel(),
) {
    LaunchedEffect(storeId) { viewModel.cargar(storeId) }
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val pedidoConfirmando = estado.pedidos.firstOrNull { it.id == estado.confirmandoId }

    SeccionScaffold(titulo = "Recepciones", alVolver = alVolver) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, estado.mensaje, viewModel::limpiarMensajes)
            when {
                estado.cargando -> CircularProgressIndicator(modifier = Modifier.padding(24.dp))

                estado.pedidos.isEmpty() ->
                    EstadoVacio(
                        titulo = "Sin entregas por recibir",
                        descripcion = "Aqui apareceran los pedidos entregados por el conductor.",
                        icono = Icons.Outlined.Inbox,
                        modifier = Modifier.fillMaxWidth(),
                    )

                else ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(estado.pedidos, key = { it.id }) { pedido ->
                            PedidoEntregadoItem(
                                pedido = pedido,
                                alConfirmar = { viewModel.solicitarConfirmacion(pedido.id) },
                            )
                        }
                    }
            }
        }
    }

    pedidoConfirmando?.let { pedido ->
        ConfirmarDialogo(
            titulo = "Confirmar recepción",
            mensaje = "¿Confirmas la recepción del pedido ${pedido.id.take(ID_LENGTH)}?",
            alConfirmar = { viewModel.confirmar(pedido.id, storeId) },
            alCancelar = viewModel::cancelarConfirmacion,
            textoConfirmar = "Confirmar",
        )
    }
}

@Composable
private fun PedidoEntregadoItem(
    pedido: Pedido,
    alConfirmar: () -> Unit,
) {
    val recibido = pedido.estado == EstadoPedido.RECIBIDO
    Card(
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Pedido ${pedido.id.take(ID_LENGTH)}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                EstadoPedidoChip(pedido.estado)
            }
            pedido.items.forEach { item ->
                Text(
                    text = "${item.nombreProducto} x ${item.cantidad}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            val fecha = pedido.aprobadoEnEpochSegundos ?: pedido.creadoEnEpochSegundos
            Text(
                text = "Entregado: ${fecha.formatearFecha()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = alConfirmar,
                enabled = !recibido,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Text(if (recibido) "Recibido" else "Confirmar recepción")
            }
        }
    }
}

private const val ID_LENGTH = 8
