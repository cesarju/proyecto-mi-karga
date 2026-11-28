package bo.umsa.mikarga.ui.screens.pedidos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.Producto
import bo.umsa.mikarga.ui.common.formatearKg

/** Selecciona productos y cantidades para una nueva solicitud. */
@Composable
fun PedidoDialog(
    productos: List<Producto>,
    cantidades: Map<String, Int>,
    guardando: Boolean,
    alCambiarCantidad: (String, Int) -> Unit,
    alGuardar: () -> Unit,
    alCerrar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Nuevo pedido") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (productos.isEmpty()) {
                    Text("No hay productos habilitados en el catalogo.")
                }
                productos.forEach { producto ->
                    FilaCantidad(
                        nombre = "${producto.nombre} (${producto.pesoKg.formatearKg()})",
                        cantidad = cantidades[producto.id] ?: 0,
                        alCambiar = { alCambiarCantidad(producto.id, it) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = alGuardar, enabled = !guardando) {
                Text(if (guardando) "Enviando..." else "Enviar solicitud")
            }
        },
        dismissButton = {
            TextButton(onClick = alCerrar, enabled = !guardando) { Text("Cancelar") }
        },
    )
}

/** Ajusta las cantidades de una solicitud antes de aprobarla. */
@Composable
fun AjustarPedidoDialog(
    pedido: Pedido?,
    cantidades: Map<String, Int>,
    alCambiarCantidad: (String, Int) -> Unit,
    alGuardar: () -> Unit,
    alCerrar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Ajustar cantidades") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                pedido?.items?.forEach { item ->
                    FilaCantidad(
                        nombre = item.nombreProducto,
                        cantidad = cantidades[item.productoId] ?: item.cantidad,
                        alCambiar = { alCambiarCantidad(item.productoId, it) },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = alGuardar) { Text("Guardar cantidades") } },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } },
    )
}

@Composable
private fun FilaCantidad(
    nombre: String,
    cantidad: Int,
    alCambiar: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = nombre, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        IconButton(onClick = { alCambiar((cantidad - UNO).coerceAtLeast(0)) }) {
            Icon(Icons.Outlined.Remove, contentDescription = "Quitar una unidad")
        }
        Text(text = cantidad.toString())
        IconButton(onClick = { alCambiar(cantidad + UNO) }) {
            Icon(Icons.Outlined.Add, contentDescription = "Agregar una unidad")
        }
    }
}

private const val UNO = 1
