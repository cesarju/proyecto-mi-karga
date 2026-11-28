package bo.umsa.mikarga.ui.screens.rutas

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.ui.common.avanceRuta
import bo.umsa.mikarga.ui.common.etiqueta
import bo.umsa.mikarga.ui.common.formatearEta
import bo.umsa.mikarga.ui.common.formatearKm
import bo.umsa.mikarga.ui.screens.common.ContadorPendientes
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.MapaRuta
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SimuladorMenu
import bo.umsa.mikarga.ui.screens.common.TarjetaRecalculo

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
        alVolver = alVolver,
        alIniciar = viewModel::iniciarRecorrido,
        alCambiarVelocidad = viewModel::cambiarVelocidad,
        alSimularDesvio = viewModel::ejecutarDesvio,
        alSimularTrafico = viewModel::ejecutarTrafico,
        alCambiarConexion = viewModel::cambiarConexion,
        alElegirAlternativa = viewModel::aplicarAlternativa,
        alAbrirMaps = {
            val uri = viewModel.uriSiguiente()
            if (uri != null) {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
            }
        },
        alRegistrarEntrega = alRegistrarEntrega,
        alConsumirMensaje = viewModel::consumirMensaje,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecorridoContenido(
    estado: RecorridoUiState,
    alVolver: () -> Unit,
    alIniciar: () -> Unit,
    alCambiarVelocidad: (VelocidadSimulacion) -> Unit,
    alSimularDesvio: () -> Unit,
    alSimularTrafico: () -> Unit,
    alCambiarConexion: (Boolean) -> Unit,
    alElegirAlternativa: () -> Unit,
    alAbrirMaps: () -> Unit,
    alRegistrarEntrega: (String, String) -> Unit,
    alConsumirMensaje: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Recorrido") },
                navigationIcon = {
                    IconButton(onClick = alVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    SimuladorMenu(
                        conectado = estado.conectado,
                        alSimularDesvio = alSimularDesvio,
                        alSimularTrafico = alSimularTrafico,
                        alCambiarConexion = alCambiarConexion,
                        alElegirAlternativa = if (estado.alternativa != null) alElegirAlternativa else null,
                    )
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, estado.mensaje, alConsumirMensaje)
            ContadorPendientes(estado.conectado, estado.registrosPendientes, Modifier.padding(horizontal = 16.dp))
            when {
                estado.cargando -> CircularProgressIndicator(modifier = Modifier.padding(24.dp))

                estado.carga == null ->
                    EstadoVacio(
                        titulo = "Sin carga asignada",
                        descripcion = "Cuando logistica te asigne una carga podras iniciar tu recorrido.",
                        modifier = Modifier.fillMaxWidth(),
                    )

                else -> {
                    val carga = estado.carga ?: return@Column
                    Text(
                        "Carga ${carga.id.take(12)} · ${carga.estado.etiqueta}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    if (!estado.enRecorrido) {
                        Button(
                            onClick = alIniciar,
                            enabled = estado.puedeIniciar,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        ) {
                            Text(if (estado.puedeIniciar) "Iniciar recorrido" else "La carga debe estar asignada")
                        }
                    }
                    if (estado.enRecorrido) {
                        RecorridoActivo(estado, alCambiarVelocidad, alAbrirMaps, alRegistrarEntrega)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecorridoActivo(
    estado: RecorridoUiState,
    alCambiarVelocidad: (VelocidadSimulacion) -> Unit,
    alAbrirMaps: () -> Unit,
    alRegistrarEntrega: (String, String) -> Unit,
) {
    val ruta = estado.ruta ?: return
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding =
            androidx.compose.foundation.layout
                .PaddingValues(16.dp),
    ) {
        item {
            TarjetaRecalculo(estado.ultimoRecalculo)
            Text("Velocidad de simulación", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VelocidadSimulacion.entries.forEach { velocidad ->
                    FilterChip(
                        selected = estado.velocidad == velocidad,
                        onClick = { alCambiarVelocidad(velocidad) },
                        label = { Text(velocidad.etiqueta) },
                    )
                }
            }
            MapaRuta(
                ruta = ruta,
                modifier = Modifier.fillMaxWidth(),
                posicionVehiculo = estado.posicion,
                trazadoSiguiente = estado.trazadoSiguiente,
                alternativa = estado.alternativa,
            )
            if (estado.alternativa != null) {
                Text(
                    "Ruta alternativa disponible (línea punteada). Tráfico simulado en el tramo principal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val siguiente = estado.siguiente
                    Text("Próxima parada", style = MaterialTheme.typography.titleMedium)
                    Text(siguiente?.let { "${it.orden}. ${it.nombre}" } ?: "Todas las paradas entregadas")
                    Text("Distancia: ${estado.distanciaSiguienteKm.formatearKm()}")
                    Text("ETA: ${estado.etaSiguienteMinutos.formatearEta()}")
                    LinearProgressIndicator(
                        progress = {
                            avanceRuta(ruta.paradas.count { it.estado == EstadoParada.ENTREGADA }, ruta.paradas.size)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(onClick = alAbrirMaps, enabled = siguiente != null, modifier = Modifier.fillMaxWidth()) {
                        Text("Abrir en Google Maps")
                    }
                    Button(
                        onClick = {
                            if (siguiente != null) {
                                alRegistrarEntrega(ruta.id, siguiente.id)
                            }
                        },
                        enabled = siguiente != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Registrar entrega en esta parada")
                    }
                }
            }
        }
        item { Text("Paradas de la ruta", style = MaterialTheme.typography.titleMedium) }
        items(ruta.paradas, key = { it.id }) { parada -> ParadaItem(parada) }
    }
}

@Composable
private fun ParadaItem(parada: ParadaRuta) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("${parada.orden}.", style = MaterialTheme.typography.titleMedium)
            Column(modifier = Modifier.weight(1f)) {
                Text(parada.nombre, style = MaterialTheme.typography.bodyLarge)
                Text(parada.direccion, style = MaterialTheme.typography.bodySmall)
                Text("ETA acumulado: ${parada.etaMinutosAcumulado.formatearEta()}", style = MaterialTheme.typography.bodySmall)
            }
            Text(parada.estado.etiqueta(), style = MaterialTheme.typography.labelSmall)
        }
    }
}
