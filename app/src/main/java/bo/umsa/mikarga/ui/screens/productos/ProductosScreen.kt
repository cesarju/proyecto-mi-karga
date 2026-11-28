package bo.umsa.mikarga.ui.screens.productos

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
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.domain.model.CategoriaProducto
import bo.umsa.mikarga.domain.model.Producto
import bo.umsa.mikarga.ui.common.EstadoActivoChip
import bo.umsa.mikarga.ui.common.formatearKg
import bo.umsa.mikarga.ui.screens.common.ConfirmarDialogo
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold

/** Catalogo con busqueda, filtro y gestion segun el rol. */
@Composable
fun ProductosScreen(
    alVolver: () -> Unit,
    puedeGestionar: Boolean,
    viewModel: ProductosViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val visibles =
        estado.productos.filter { producto ->
            val coincide =
                estado.busqueda.isBlank() || producto.nombre.contains(estado.busqueda, ignoreCase = true)
            coincide && (estado.categoria == null || producto.categoria == estado.categoria)
        }

    SeccionScaffold("Productos", alVolver) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, estado.mensaje, viewModel::consumirMensaje)
            FiltrosProductos(estado, viewModel)
            if (puedeGestionar) {
                Button(
                    onClick = viewModel::abrirCrear,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) { Text("Nuevo producto") }
            }
            if (estado.cargando) {
                CircularProgressIndicator(modifier = Modifier.padding(24.dp))
            } else if (visibles.isEmpty()) {
                EstadoVacio(
                    titulo = "No hay productos",
                    descripcion = "Ajusta la busqueda o crea un producto nuevo.",
                    icono = Icons.Outlined.Inventory2,
                    textoAccion = if (puedeGestionar) "Nuevo producto" else null,
                    alAccion = if (puedeGestionar) viewModel::abrirCrear else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(visibles, key = { it.id }) { producto ->
                        ProductoItem(
                            producto = producto,
                            puedeGestionar = puedeGestionar,
                            alEditar = { viewModel.abrirEditar(producto) },
                            alCambiarActivo = { viewModel.solicitarCambioActivo(producto, !producto.activo) },
                        )
                    }
                }
            }
        }
    }

    estado.formulario?.let { formulario ->
        ProductoDialog(
            formulario = formulario,
            error = estado.errorFormulario,
            guardando = estado.guardando,
            alCambiarNombre = viewModel::cambiarNombre,
            alCambiarCategoria = viewModel::cambiarCategoriaFormulario,
            alCambiarUnidad = viewModel::cambiarUnidad,
            alCambiarPeso = viewModel::cambiarPeso,
            alCambiarPrecio = viewModel::cambiarPrecio,
            alGuardar = viewModel::guardar,
            alCerrar = viewModel::cerrarFormulario,
        )
    }
    estado.confirmacion?.let { confirmacion ->
        ConfirmarDialogo(
            titulo = if (confirmacion.activo) "Habilitar producto" else "Deshabilitar producto",
            mensaje =
                if (confirmacion.activo) {
                    "El producto ${confirmacion.producto.nombre} podra usarse en nuevos pedidos."
                } else {
                    "El producto ${confirmacion.producto.nombre} no podra usarse en nuevos pedidos."
                },
            alConfirmar = viewModel::confirmarCambioActivo,
            alCancelar = viewModel::cancelarCambioActivo,
            textoConfirmar = if (confirmacion.activo) "Habilitar" else "Deshabilitar",
        )
    }
}

@Composable
private fun FiltrosProductos(
    estado: ProductosUiState,
    viewModel: ProductosViewModel,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        OutlinedTextField(
            value = estado.busqueda,
            onValueChange = viewModel::cambiarBusqueda,
            label = { Text("Buscar producto") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            FilterChip(
                selected = estado.categoria == null,
                onClick = { viewModel.cambiarFiltroCategoria(null) },
                label = { Text("Todos") },
            )
            CategoriaProducto.entries.forEach { categoria ->
                FilterChip(
                    selected = estado.categoria == categoria,
                    onClick = { viewModel.cambiarFiltroCategoria(categoria) },
                    label = { Text(categoria.etiqueta) },
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun ProductoItem(
    producto: Producto,
    puedeGestionar: Boolean,
    alEditar: () -> Unit,
    alCambiarActivo: () -> Unit,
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
                    text = producto.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                EstadoActivoChip(producto.activo)
            }
            Text(
                text = "${producto.categoria.etiqueta} · ${producto.pesoKg.formatearKg()} por ${producto.unidad}",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (puedeGestionar) {
                Row(modifier = Modifier.padding(top = 8.dp)) {
                    TextButton(onClick = alEditar) { Text("Editar") }
                    TextButton(onClick = alCambiarActivo) {
                        Text(if (producto.activo) "Deshabilitar" else "Habilitar")
                    }
                }
            }
        }
    }
}
