package bo.umsa.mikarga.ui.screens.rutas

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.BuildConfig
import bo.umsa.mikarga.R
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.ui.common.EstadoCargaChip
import bo.umsa.mikarga.ui.common.EstadoParadaChip
import bo.umsa.mikarga.ui.common.avanceRuta
import bo.umsa.mikarga.ui.common.formatearEta
import bo.umsa.mikarga.ui.common.formatearKm
import bo.umsa.mikarga.ui.components.BotonPrincipal
import bo.umsa.mikarga.ui.components.TarjetaMiKarga
import bo.umsa.mikarga.ui.screens.common.ContadorPendientes
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.MapaRuta
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SimuladorMenu
import bo.umsa.mikarga.ui.screens.common.TarjetaRecalculo
import bo.umsa.mikarga.ui.theme.Dimens

/** Recorrido del conductor con simulacion de movimiento y menu de simulador. */
@Composable
fun RecorridoScreen(
    conductorId: String,
    alVolver: () -> Unit,
    alRegistrarEntrega: (String, String) -> Unit,
    viewModel: RecorridoViewModel = hiltViewModel(),
) {
    LaunchedEffect(conductorId) { viewModel.inicializar(conductorId) }
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    val gpsViewModel: GpsViewModel = hiltViewModel()
    val estadoGps by gpsViewModel.estado.collectAsStateWithLifecycle()
    val permisosUbicacion =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { resultados ->
            gpsViewModel.onResultadoPermisos(resultados.values.all { concedido -> concedido })
        }
    LaunchedEffect(Unit) { gpsViewModel.refrescar() }

    if (!estado.gpsVerificado) {
        PermisoGpsScreen(
            alContinuar = { viewModel.confirmarGps(estadoGps.listo) },
            alVolver = alVolver,
            estadoGps = estadoGps,
            alSolicitar = { permisosUbicacion.launch(gpsViewModel.permisos().toTypedArray()) },
        )
        return
    }

    val cargaId = estado.ruta?.cargaId
    LaunchedEffect(estado.enRecorrido, cargaId) {
        if (estado.enRecorrido && cargaId != null) {
            gpsViewModel.iniciar(cargaId)
        } else {
            gpsViewModel.detener()
        }
    }

    val context = LocalContext.current
    RecorridoContenido(
        estado = estado,
        simulador =
            AccionesSimulador(
                alSimularDesvio = viewModel::ejecutarDesvio,
                alSimularTrafico = viewModel::ejecutarTrafico,
                alCambiarConexion = viewModel::cambiarConexion,
                alElegirAlternativa = viewModel::aplicarAlternativa,
                alCambiarVelocidad = viewModel::cambiarVelocidad,
            ),
        alVolver = alVolver,
        alIniciar = viewModel::iniciarRecorrido,
        alAbrirMaps = {
            val uri = viewModel.uriRutaCompleta()
            if (uri != null) {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
            }
        },
        alRegistrarEntrega = alRegistrarEntrega,
        alConsumirMensaje = viewModel::consumirMensaje,
        alReintentar = viewModel::reintentar,
    )
}

/** Acciones del simulador de la demo, agrupadas para no alargar las firmas. */
private class AccionesSimulador(
    val alSimularDesvio: () -> Unit,
    val alSimularTrafico: () -> Unit,
    val alCambiarConexion: (Boolean) -> Unit,
    val alElegirAlternativa: () -> Unit,
    val alCambiarVelocidad: (VelocidadSimulacion) -> Unit,
)

@Composable
private fun RecorridoContenido(
    estado: RecorridoUiState,
    simulador: AccionesSimulador,
    alVolver: () -> Unit,
    alIniciar: () -> Unit,
    alAbrirMaps: () -> Unit,
    alRegistrarEntrega: (String, String) -> Unit,
    alConsumirMensaje: () -> Unit,
    alReintentar: () -> Unit,
) {
    val barra: @Composable () -> Unit = { BarraRecorrido(estado, simulador, alVolver) }
    val ruta = estado.ruta
    if (estado.enRecorrido && ruta != null) {
        RecorridoActivo(estado, ruta, barra, alAbrirMaps, alRegistrarEntrega, alConsumirMensaje)
        return
    }
    Scaffold(topBar = barra) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Dimens.M),
        ) {
            val errorEnLinea = estado.carga == null && estado.error != null
            Mensajes(if (errorEnLinea) null else estado.error, estado.mensaje, alConsumirMensaje)
            ContadorPendientes(estado.conectado, estado.registrosPendientes, Modifier.padding(horizontal = Dimens.M))
            when {
                estado.cargando -> Cargando()

                errorEnLinea ->
                    EstadoVacio(
                        titulo = stringResource(R.string.recorrido_error_titulo),
                        descripcion = estado.error.orEmpty().ifBlank { stringResource(R.string.recorrido_error_detalle) },
                        icono = Icons.Outlined.ErrorOutline,
                        textoAccion = stringResource(R.string.accion_reintentar),
                        alAccion = alReintentar,
                        modifier = Modifier.fillMaxWidth(),
                    )

                estado.carga == null ->
                    EstadoVacio(
                        titulo = stringResource(R.string.recorrido_sin_carga_titulo),
                        descripcion = stringResource(R.string.recorrido_sin_carga_detalle),
                        icono = Icons.Outlined.LocalShipping,
                        modifier = Modifier.fillMaxWidth(),
                    )

                else -> AntesDeIniciar(estado, estado.carga, alIniciar)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BarraRecorrido(
    estado: RecorridoUiState,
    simulador: AccionesSimulador,
    alVolver: () -> Unit,
) {
    TopAppBar(
        title = { Text(stringResource(R.string.recorrido_titulo)) },
        navigationIcon = {
            IconButton(onClick = alVolver) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.accion_volver))
            }
        },
        actions = {
            if (BuildConfig.FLAVOR == "demo") {
                SimuladorMenu(
                    conectado = estado.conectado,
                    alSimularDesvio = simulador.alSimularDesvio,
                    alSimularTrafico = simulador.alSimularTrafico,
                    alCambiarConexion = simulador.alCambiarConexion,
                    alElegirAlternativa = if (estado.alternativa != null) simulador.alElegirAlternativa else null,
                    velocidad = estado.velocidad,
                    alCambiarVelocidad = simulador.alCambiarVelocidad,
                )
            }
        },
    )
}

@Composable
private fun Cargando() {
    val descripcion = stringResource(R.string.recorrido_cargando)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.Xl)
                .semantics { contentDescription = descripcion },
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun AntesDeIniciar(
    estado: RecorridoUiState,
    carga: Carga,
    alIniciar: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = Dimens.M),
        verticalArrangement = Arrangement.spacedBy(Dimens.M),
    ) {
        TarjetaMiKarga(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.S),
            ) {
                Text(
                    text = stringResource(R.string.recorrido_carga_titulo, carga.id.take(ID_VISIBLE)),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                EstadoCargaChip(carga.estado)
            }
            estado.ruta?.let { ruta ->
                Text(
                    text =
                        stringResource(
                            R.string.recorrido_resumen,
                            ruta.paradas.size,
                            ruta.distanciaTotalKm.formatearKm(),
                            ruta.etaTotalMinutos.formatearEta(),
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        BotonPrincipal(
            texto = stringResource(R.string.recorrido_iniciar),
            icono = Icons.Outlined.PlayArrow,
            habilitado = estado.puedeIniciar,
            alPulsar = alIniciar,
        )
        if (!estado.puedeIniciar) {
            Text(
                text = stringResource(R.string.recorrido_debe_estar_asignada),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Mapa a pantalla completa con un panel inferior deslizable para la parada en curso. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecorridoActivo(
    estado: RecorridoUiState,
    ruta: Ruta,
    barra: @Composable () -> Unit,
    alAbrirMaps: () -> Unit,
    alRegistrarEntrega: (String, String) -> Unit,
    alConsumirMensaje: () -> Unit,
) {
    BottomSheetScaffold(
        scaffoldState = rememberBottomSheetScaffoldState(),
        sheetPeekHeight = Dimens.Xxl * PESTANA_PANEL,
        topBar = barra,
        sheetContent = { PanelParada(estado, ruta, alAbrirMaps, alRegistrarEntrega) },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            MapaRuta(
                ruta = ruta,
                modifier = Modifier.fillMaxSize(),
                posicionVehiculo = estado.posicion,
                trazadoSiguiente = estado.trazadoSiguiente,
                alternativa = estado.alternativa,
                ocuparTodo = true,
            )
            Column(modifier = Modifier.align(Alignment.TopCenter)) {
                Mensajes(estado.error, estado.mensaje, alConsumirMensaje)
                ContadorPendientes(estado.conectado, estado.registrosPendientes, Modifier.padding(horizontal = Dimens.M))
            }
        }
    }
}

@Composable
private fun PanelParada(
    estado: RecorridoUiState,
    ruta: Ruta,
    alAbrirMaps: () -> Unit,
    alRegistrarEntrega: (String, String) -> Unit,
) {
    val siguiente = estado.siguiente
    val entregadas = ruta.paradas.count { it.estado == EstadoParada.ENTREGADA }
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = Dimens.M, end = Dimens.M, bottom = Dimens.Xl),
        verticalArrangement = Arrangement.spacedBy(Dimens.S),
    ) {
        item {
            Text(
                text = stringResource(R.string.recorrido_proxima_parada),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = siguiente?.let { "${it.orden}. ${it.nombre}" } ?: stringResource(R.string.recorrido_completado),
                style = MaterialTheme.typography.titleLarge,
            )
            if (siguiente != null) {
                Text(
                    text =
                        stringResource(
                            R.string.recorrido_distancia_eta,
                            estado.distanciaSiguienteKm.formatearKm(),
                            estado.etaSiguienteMinutos.formatearEta(),
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            Text(
                text = stringResource(R.string.recorrido_avance, entregadas, ruta.paradas.size),
                style = MaterialTheme.typography.bodyMedium,
            )
            LinearProgressIndicator(
                progress = { avanceRuta(entregadas, ruta.paradas.size) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            BotonPrincipal(
                texto = stringResource(R.string.recorrido_registrar_entrega),
                icono = Icons.Outlined.TaskAlt,
                habilitado = siguiente != null,
                alPulsar = { siguiente?.let { alRegistrarEntrega(ruta.id, it.id) } },
            )
        }
        item {
            OutlinedButton(
                onClick = alAbrirMaps,
                enabled = siguiente != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.AreaTactil),
            ) {
                Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(Dimens.Icono))
                Spacer(Modifier.width(Dimens.S))
                Text(stringResource(R.string.recorrido_abrir_maps))
            }
        }
        item { TarjetaRecalculo(estado.ultimoRecalculo) }
        if (BuildConfig.FLAVOR == "demo" && estado.alternativa != null) {
            item {
                Text(
                    text = stringResource(R.string.recorrido_alternativa_demo),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        item {
            Text(
                text = stringResource(R.string.recorrido_paradas_titulo),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = Dimens.S),
            )
        }
        items(ruta.paradas, key = { it.id }) { parada -> ParadaItem(parada) }
    }
}

@Composable
private fun ParadaItem(parada: ParadaRuta) {
    TarjetaMiKarga(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(Dimens.M),
        ) {
            Text("${parada.orden}.", style = MaterialTheme.typography.titleMedium)
            Column(modifier = Modifier.weight(1f)) {
                Text(parada.nombre, style = MaterialTheme.typography.bodyLarge)
                Text(
                    parada.direccion,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.recorrido_parada_eta, parada.etaMinutosAcumulado.formatearEta()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            EstadoParadaChip(parada.estado)
        }
    }
}

private const val ID_VISIBLE = 12
private const val PESTANA_PANEL = 5
