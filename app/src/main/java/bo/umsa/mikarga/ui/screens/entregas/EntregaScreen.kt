package bo.umsa.mikarga.ui.screens.entregas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.domain.model.EvidenciaEntrega
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.TipoEvidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import bo.umsa.mikarga.ui.common.ResultadoEntregaChip
import bo.umsa.mikarga.ui.common.SeveridadIncidenciaChip
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold
import kotlinx.coroutines.launch

/** Cierre de una parada con cantidades, evidencia, firma e incidencia opcional. */
@Composable
fun EntregaScreen(
    conductorId: String,
    rutaId: String,
    paradaId: String,
    alVolver: () -> Unit,
    alTerminar: () -> Unit,
    viewModel: EntregaViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.cargar(conductorId, rutaId, paradaId) }
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val alcance = rememberCoroutineScope()

    LaunchedEffect(estado.registrado) {
        if (estado.registrado) alTerminar()
    }

    SeccionScaffold(titulo = "Registrar entrega", alVolver = alVolver) { padding ->
        Column(
            modifier =
                Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Mensajes(estado.error, estado.mensaje, viewModel::limpiarMensajes)
            val parada = estado.parada
            val pedido = estado.pedido
            when {
                estado.cargando -> CircularProgressIndicator(modifier = Modifier.padding(24.dp))

                parada == null || pedido == null ->
                    EstadoVacio(
                        titulo = "Parada no disponible",
                        descripcion = "No se encontro la parada o el pedido de esta entrega.",
                        icono = Icons.Outlined.AssignmentTurnedIn,
                        modifier = Modifier.fillMaxWidth(),
                    )

                else -> {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ParadaCard(parada)
                        ResultadoFiltros(estado.resultado, viewModel::seleccionarResultado)
                        ProductosCard(
                            productos = pedido.items,
                            cantidades = estado.cantidades,
                            soloLectura = estado.resultado == ResultadoEntrega.COMPLETA,
                            alCambiar = viewModel::cambiarCantidad,
                        )
                        OutlinedTextField(
                            value = estado.nombreReceptor,
                            onValueChange = viewModel::cambiarNombreReceptor,
                            label = { Text("Nombre del receptor") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        EvidenciaSection(
                            evidencias = estado.evidencias,
                            alAgregarCamara = {},
                            alAgregarCamaraRef = { referencia ->
                                viewModel.agregarEvidencia(
                                    EvidenciaEntrega(TipoEvidencia.FOTO_CAMARA, referencia),
                                )
                            },
                            alAgregarImagen = {},
                            alAgregarImagenRef = { referencia ->
                                viewModel.agregarEvidencia(
                                    EvidenciaEntrega(TipoEvidencia.IMAGEN, referencia),
                                )
                            },
                            alAgregarEjemplo = {
                                viewModel.agregarEvidencia(
                                    EvidenciaEntrega(
                                        tipo = TipoEvidencia.IMAGEN_EJEMPLO,
                                        referencia =
                                            "ejemplo://entrega/" + System.currentTimeMillis(),
                                    ),
                                )
                            },
                            alQuitar = viewModel::quitarEvidencia,
                        )
                        FirmaCanvas(
                            trazos = estado.trazosFirma,
                            alCambiar = viewModel::cambiarFirma,
                            alLimpiar = { viewModel.cambiarFirma(emptyList()) },
                        )
                        if (estado.trazosFirma.isNotEmpty()) {
                            Text(
                                text = "Firma registrada",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IncidenciaCard(
                            tipo = estado.incidenciaTipo,
                            severidad = estado.incidenciaSeveridad,
                            descripcion = estado.incidenciaDescripcion,
                            alConfigurar = viewModel::configurarIncidencia,
                        )
                        Button(
                            onClick = { alcance.launch { viewModel.registrar() } },
                            enabled =
                                !estado.guardando &&
                                    estado.resultado != null &&
                                    estado.nombreReceptor.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (estado.guardando) "Registrando..." else "Registrar entrega")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParadaCard(parada: ParadaRuta) {
    Card(
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(parada.nombre, style = MaterialTheme.typography.titleMedium)
            Text(
                text = parada.direccion,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Orden ${parada.orden} · ${parada.estado.name}",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun ResultadoFiltros(
    resultado: ResultadoEntrega?,
    alSeleccionar: (ResultadoEntrega) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Resultado",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (resultado != null) ResultadoEntregaChip(resultado)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ResultadoEntrega.entries.forEach { valor ->
                FilterChip(
                    selected = resultado == valor,
                    onClick = { alSeleccionar(valor) },
                    label = { Text(valor.etiqueta) },
                )
            }
        }
    }
}

@Composable
private fun ProductosCard(
    productos: List<ItemPedido>,
    cantidades: Map<String, Pair<Int, Int>>,
    soloLectura: Boolean,
    alCambiar: (String, Int, Int) -> Unit,
) {
    Card(
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Productos", style = MaterialTheme.typography.titleMedium)
            productos.forEach { item ->
                val (entregada, pendiente) =
                    cantidades[item.productoId] ?: (item.cantidad to CERO)
                Text(
                    text = "${item.nombreProducto} · esperada: ${item.cantidad}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Entregada: $entregada · Pendiente: $pendiente",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = entregada.toString(),
                        onValueChange = { texto ->
                            val nuevo = texto.toIntOrNull()?.coerceIn(CERO, item.cantidad) ?: CERO
                            alCambiar(item.productoId, nuevo, item.cantidad - nuevo)
                        },
                        label = { Text("Entregada") },
                        enabled = !soloLectura,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = pendiente.toString(),
                        onValueChange = { texto ->
                            val nuevo = texto.toIntOrNull()?.coerceIn(CERO, item.cantidad) ?: CERO
                            alCambiar(item.productoId, item.cantidad - nuevo, nuevo)
                        },
                        label = { Text("Pendiente") },
                        enabled = !soloLectura,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun IncidenciaCard(
    tipo: TipoIncidencia?,
    severidad: SeveridadIncidencia?,
    descripcion: String,
    alConfigurar: (TipoIncidencia?, SeveridadIncidencia?, String) -> Unit,
) {
    Card(
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Incidencia (opcional)", style = MaterialTheme.typography.titleMedium)
            Text("Tipo", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TipoIncidencia.entries.forEach { valor ->
                    FilterChip(
                        selected = tipo == valor,
                        onClick = { alConfigurar(valor, severidad, descripcion) },
                        label = { Text(valor.etiqueta) },
                    )
                }
            }
            Text("Severidad", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SeveridadIncidencia.entries.forEach { valor ->
                    FilterChip(
                        selected = severidad == valor,
                        onClick = { alConfigurar(tipo, valor, descripcion) },
                        label = { Text(valor.etiqueta) },
                    )
                }
            }
            if (severidad != null) SeveridadIncidenciaChip(severidad)
            OutlinedTextField(
                value = descripcion,
                onValueChange = { alConfigurar(tipo, severidad, it) },
                label = { Text("Descripción") },
                modifier = Modifier.fillMaxWidth(),
            )
            if (severidad?.esGrave == true) {
                Text(
                    text = "Una incidencia grave recalculará la ruta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

private const val CERO = 0
