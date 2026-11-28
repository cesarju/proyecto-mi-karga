package bo.umsa.mikarga.ui.screens.cargas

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
import androidx.compose.material.icons.outlined.LocalShipping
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
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.EstadoCarga
import bo.umsa.mikarga.domain.reglas.CalculadoraPeso
import bo.umsa.mikarga.ui.common.EstadoCargaChip
import bo.umsa.mikarga.ui.common.formatearFecha
import bo.umsa.mikarga.ui.screens.common.ConfirmarDialogo
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold

/** Lista de cargas con filtro y acceso al detalle. */
@Composable
fun CargasScreen(
    alVolver: () -> Unit,
    viewModel: CargasViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.inicializar() }
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val visibles = estado.cargas.filter { estado.filtro == null || it.estado == estado.filtro }

    SeccionScaffold("Cargas", alVolver) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, estado.mensaje, viewModel::consumirMensaje)
            FiltrosCargas(estado.filtro, viewModel::cambiarFiltro)
            Button(
                onClick = viewModel::abrirCrear,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) { Text("Nueva carga") }
            if (estado.cargando) {
                CircularProgressIndicator(modifier = Modifier.padding(24.dp))
            } else if (visibles.isEmpty()) {
                EstadoVacio(
                    titulo = "No hay cargas",
                    descripcion = "Agrupa pedidos aprobados para crear la primera carga.",
                    icono = Icons.Outlined.LocalShipping,
                    textoAccion = "Nueva carga",
                    alAccion = viewModel::abrirCrear,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
            titulo = "Cambiar estado de la carga",
            mensaje = "La carga pasara a ${confirmacion.destino.etiqueta.lowercase()}.",
            alConfirmar = viewModel::confirmarCambioEstado,
            alCancelar = viewModel::cancelarCambioEstado,
            textoConfirmar = "Confirmar",
        )
    }
}

@Composable
private fun FiltrosCargas(
    filtro: EstadoCarga?,
    alCambiar: (EstadoCarga?) -> Unit,
) {
    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        FilterChip(
            selected = filtro == null,
            onClick = { alCambiar(null) },
            label = { Text("Todas") },
        )
        EstadoCarga.entries.forEach { estado ->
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
    val conductor = estado.conductores.firstOrNull { it.id == carga.conductorId }?.nombre ?: "Sin asignar"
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
                    text = "Carga ${carga.id.take(LAST_ID)}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                EstadoCargaChip(carga.estado)
            }
            Text("Conductor: $conductor")
            Text("Creada: ${carga.creadaEnEpochSegundos.formatearFecha()}")
            BarraProgreso(peso, capacidad, modifier = Modifier.padding(top = 8.dp))
            TextButton(onClick = alAbrir) { Text("Ver detalle") }
        }
    }
}

private const val LAST_ID = 8
