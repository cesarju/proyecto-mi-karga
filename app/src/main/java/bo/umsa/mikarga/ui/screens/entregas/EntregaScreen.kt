package bo.umsa.mikarga.ui.screens.entregas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.R
import bo.umsa.mikarga.domain.model.ItemPedido
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.Pedido
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.domain.model.SeveridadIncidencia
import bo.umsa.mikarga.domain.model.TipoIncidencia
import bo.umsa.mikarga.ui.common.EstadoParadaChip
import bo.umsa.mikarga.ui.common.tono
import bo.umsa.mikarga.ui.components.BotonPrincipal
import bo.umsa.mikarga.ui.components.CargandoCentrado
import bo.umsa.mikarga.ui.components.ChipEstado
import bo.umsa.mikarga.ui.components.TarjetaMiKarga
import bo.umsa.mikarga.ui.components.TonoEstado
import bo.umsa.mikarga.ui.components.acento
import bo.umsa.mikarga.ui.components.colores
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold
import bo.umsa.mikarga.ui.theme.Dimens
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

    val parada = estado.parada
    val pedido = estado.pedido
    val errorEnLinea = !estado.cargando && estado.error != null && (parada == null || pedido == null)

    SeccionScaffold(
        titulo = stringResource(R.string.entrega_titulo),
        alVolver = alVolver,
        barraInferior =
            if (!estado.cargando && parada != null && pedido != null) {
                { BarraConfirmar(estado) { alcance.launch { viewModel.registrar() } } }
            } else {
                null
            },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Dimens.M),
        ) {
            Mensajes(if (errorEnLinea) null else estado.error, estado.mensaje, viewModel::limpiarMensajes)
            when {
                estado.cargando -> CargandoCentrado(stringResource(R.string.entrega_cargando))

                parada == null || pedido == null ->
                    EstadoVacio(
                        titulo = stringResource(R.string.entrega_parada_no_disponible),
                        descripcion =
                            estado.error.orEmpty().ifBlank {
                                stringResource(R.string.entrega_parada_no_disponible_detalle)
                            },
                        icono = Icons.Outlined.AssignmentTurnedIn,
                        textoAccion = stringResource(R.string.accion_reintentar),
                        alAccion = { viewModel.cargar(conductorId, rutaId, paradaId) },
                        modifier = Modifier.fillMaxWidth(),
                    )

                else -> FormularioEntrega(estado, parada, pedido, viewModel)
            }
        }
    }
}

@Composable
private fun FormularioEntrega(
    estado: EntregaUiState,
    parada: ParadaRuta,
    pedido: Pedido,
    viewModel: EntregaViewModel,
) {
    Column(
        modifier = Modifier.padding(horizontal = Dimens.M),
        verticalArrangement = Arrangement.spacedBy(Dimens.M),
    ) {
        CabeceraParada(parada)
        SeccionResultado(estado.resultado, viewModel::seleccionarResultado)
        SeccionProductos(
            productos = pedido.items,
            cantidades = estado.cantidades,
            soloLectura = estado.resultado == ResultadoEntrega.COMPLETA,
            alCambiar = viewModel::cambiarCantidad,
        )
        TarjetaMiKarga(modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.entrega_receptor_titulo), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = estado.nombreReceptor,
                onValueChange = viewModel::cambiarNombreReceptor,
                label = { Text(stringResource(R.string.entrega_receptor_nombre)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            FirmaCanvas(
                trazos = estado.trazosFirma,
                alCambiar = viewModel::cambiarFirma,
                alLimpiar = { viewModel.cambiarFirma(emptyList()) },
            )
            if (estado.trazosFirma.isNotEmpty()) {
                ChipEstado(stringResource(R.string.entrega_firma_registrada), TonoEstado.EXITO)
            }
        }
        TarjetaMiKarga(modifier = Modifier.fillMaxWidth()) {
            EvidenciaSection(
                evidencias = estado.evidencias,
                alAgregar = viewModel::agregarEvidencia,
                alQuitar = viewModel::quitarEvidencia,
            )
        }
        SeccionIncidencia(
            tipo = estado.incidenciaTipo,
            severidad = estado.incidenciaSeveridad,
            descripcion = estado.incidenciaDescripcion,
            alConfigurar = viewModel::configurarIncidencia,
        )
        Spacer(Modifier.size(Dimens.S))
    }
}

@Composable
private fun CabeceraParada(parada: ParadaRuta) {
    TarjetaMiKarga(modifier = Modifier.fillMaxWidth(), acento = parada.estado.tono().acento()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.S),
        ) {
            Text(
                text = parada.nombre,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            EstadoParadaChip(parada.estado)
        }
        Text(
            text = parada.direccion,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.entrega_parada_orden, parada.orden),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SeccionResultado(
    resultado: ResultadoEntrega?,
    alSeleccionar: (ResultadoEntrega) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.S)) {
        Text(stringResource(R.string.entrega_resultado_titulo), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.S), modifier = Modifier.fillMaxWidth()) {
            ResultadoEntrega.entries.forEach { valor ->
                OpcionResultado(
                    resultado = valor,
                    seleccionado = resultado == valor,
                    alPulsar = { alSeleccionar(valor) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun ResultadoEntrega.icono(): ImageVector =
    when (this) {
        ResultadoEntrega.COMPLETA -> Icons.Outlined.CheckCircle
        ResultadoEntrega.PARCIAL -> Icons.Outlined.PendingActions
        ResultadoEntrega.FALLIDA -> Icons.Outlined.Cancel
    }

/** Opcion grande del resultado: se rellena con el color del resultado al elegirla. */
@Composable
private fun OpcionResultado(
    resultado: ResultadoEntrega,
    seleccionado: Boolean,
    alPulsar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tono = resultado.tono()
    val (fondo, sobreFondo) = tono.colores()
    val colorFondo = if (seleccionado) fondo else MaterialTheme.colorScheme.surface
    val colorContenido = if (seleccionado) sobreFondo else MaterialTheme.colorScheme.onSurface
    val borde =
        if (seleccionado) {
            BorderStroke(Dimens.Trazo, tono.acento())
        } else {
            BorderStroke(Dimens.Borde, MaterialTheme.colorScheme.outlineVariant)
        }
    Surface(
        selected = seleccionado,
        onClick = alPulsar,
        shape = MaterialTheme.shapes.medium,
        color = colorFondo,
        contentColor = colorContenido,
        border = borde,
        modifier = modifier.heightIn(min = Dimens.AltoBoton + Dimens.S),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(Dimens.S),
        ) {
            Icon(resultado.icono(), contentDescription = null, modifier = Modifier.size(Dimens.Icono))
            Text(resultado.etiqueta, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun SeccionProductos(
    productos: List<ItemPedido>,
    cantidades: Map<String, Pair<Int, Int>>,
    soloLectura: Boolean,
    alCambiar: (String, Int, Int) -> Unit,
) {
    TarjetaMiKarga(modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.entrega_productos_titulo), style = MaterialTheme.typography.titleMedium)
        productos.forEachIndexed { indice, item ->
            if (indice > 0) HorizontalDivider()
            val (entregada, pendiente) = cantidades[item.productoId] ?: (item.cantidad to CERO)
            FilaProducto(item, entregada, pendiente, soloLectura, alCambiar)
        }
    }
}

@Composable
private fun FilaProducto(
    item: ItemPedido,
    entregada: Int,
    pendiente: Int,
    soloLectura: Boolean,
    alCambiar: (String, Int, Int) -> Unit,
) {
    fun fijar(nueva: Int) = alCambiar(item.productoId, nueva, item.cantidad - nueva)
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.Xs)) {
        Text(item.nombreProducto, style = MaterialTheme.typography.titleSmall)
        Text(
            text = stringResource(R.string.entrega_esperada, item.cantidad),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.S),
        ) {
            IconButton(
                onClick = { fijar(ajustarEntregada(entregada, -1, item.cantidad)) },
                enabled = !soloLectura && entregada > CERO,
            ) {
                Icon(
                    Icons.Outlined.Remove,
                    contentDescription = stringResource(R.string.entrega_disminuir, item.nombreProducto),
                )
            }
            OutlinedTextField(
                value = entregada.toString(),
                onValueChange = { texto -> fijar(texto.toIntOrNull()?.coerceIn(CERO, item.cantidad) ?: CERO) },
                label = { Text(stringResource(R.string.entrega_entregada)) },
                enabled = !soloLectura,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(Dimens.Xxl * 2 + Dimens.S),
            )
            IconButton(
                onClick = { fijar(ajustarEntregada(entregada, 1, item.cantidad)) },
                enabled = !soloLectura && entregada < item.cantidad,
            ) {
                Icon(
                    Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.entrega_aumentar, item.nombreProducto),
                )
            }
            Spacer(Modifier.weight(1f))
            ChipEstado(
                texto = stringResource(R.string.entrega_pendiente, pendiente),
                tono = if (pendiente == CERO) TonoEstado.EXITO else TonoEstado.ADVERTENCIA,
            )
        }
    }
}

@Composable
private fun SeccionIncidencia(
    tipo: TipoIncidencia?,
    severidad: SeveridadIncidencia?,
    descripcion: String,
    alConfigurar: (TipoIncidencia?, SeveridadIncidencia?, String) -> Unit,
) {
    var activa by rememberSaveable { mutableStateOf(tipo != null || severidad != null || descripcion.isNotBlank()) }
    TarjetaMiKarga(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.AreaTactil)
                    .toggleable(
                        value = activa,
                        role = Role.Switch,
                        onValueChange = {
                            activa = it
                            if (!it) alConfigurar(null, null, "")
                        },
                    ),
        ) {
            Text(
                text = stringResource(R.string.entrega_incidencia_titulo),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Switch(checked = activa, onCheckedChange = null)
        }
        AnimatedVisibility(visible = activa) {
            CamposIncidencia(tipo, severidad, descripcion, alConfigurar)
        }
    }
}

@Composable
private fun CamposIncidencia(
    tipo: TipoIncidencia?,
    severidad: SeveridadIncidencia?,
    descripcion: String,
    alConfigurar: (TipoIncidencia?, SeveridadIncidencia?, String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.S)) {
        Text(stringResource(R.string.entrega_incidencia_tipo), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.S)) {
            TipoIncidencia.entries.forEach { valor ->
                FilterChip(
                    selected = tipo == valor,
                    onClick = { alConfigurar(valor, severidad, descripcion) },
                    label = { Text(valor.etiqueta) },
                )
            }
        }
        Text(stringResource(R.string.entrega_incidencia_severidad), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.S)) {
            SeveridadIncidencia.entries.forEach { valor ->
                val (fondo, sobreFondo) = valor.tono().colores()
                FilterChip(
                    selected = severidad == valor,
                    onClick = { alConfigurar(tipo, valor, descripcion) },
                    label = { Text(valor.etiqueta) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = fondo,
                            selectedLabelColor = sobreFondo,
                        ),
                )
            }
        }
        OutlinedTextField(
            value = descripcion,
            onValueChange = { alConfigurar(tipo, severidad, it) },
            label = { Text(stringResource(R.string.entrega_incidencia_descripcion)) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (severidad?.esGrave == true) {
            Text(
                text = stringResource(R.string.entrega_incidencia_grave),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** Barra fija con el boton de confirmar; explica que falta cuando esta deshabilitado. */
@Composable
private fun BarraConfirmar(
    estado: EntregaUiState,
    alConfirmar: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = Dimens.S) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Dimens.S),
            modifier = Modifier.navigationBarsPadding().padding(Dimens.M),
        ) {
            if (!estado.puedeConfirmar && !estado.guardando) {
                Text(
                    text = stringResource(R.string.entrega_requisitos),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            BotonPrincipal(
                texto =
                    stringResource(
                        if (estado.guardando) R.string.entrega_registrando else R.string.entrega_confirmar,
                    ),
                icono = Icons.Outlined.TaskAlt,
                habilitado = estado.puedeConfirmar,
                cargando = estado.guardando,
                alPulsar = alConfirmar,
            )
        }
    }
}

private const val CERO = 0
