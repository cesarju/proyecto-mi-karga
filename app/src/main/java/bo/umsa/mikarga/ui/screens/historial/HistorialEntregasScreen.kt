package bo.umsa.mikarga.ui.screens.historial

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.domain.model.EntregaResumen
import bo.umsa.mikarga.domain.model.ResultadoEntrega
import bo.umsa.mikarga.ui.common.ResultadoEntregaChip
import bo.umsa.mikarga.ui.common.formatearFecha
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

/** Historial filtrable de entregas registradas. */
@Composable
fun HistorialEntregasScreen(
    alVolver: () -> Unit,
    viewModel: HistorialEntregasViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    var textoDesde by rememberSaveable { mutableStateOf("") }
    var textoHasta by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) { viewModel.cargar() }

    SeccionScaffold("Historial de entregas", alVolver) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, null, viewModel::limpiarError)
            FiltrosEntregas(
                estado = estado,
                textoDesde = textoDesde,
                textoHasta = textoHasta,
                alCambiarDesde = { textoDesde = it },
                alCambiarHasta = { textoHasta = it },
                alFiltrarResultado = viewModel::filtrarResultado,
                alFiltrarConductor = viewModel::filtrarConductor,
                alAplicarFechas = viewModel::filtrarFechas,
                alLimpiar = {
                    textoDesde = ""
                    textoHasta = ""
                    viewModel.limpiarFiltros()
                },
                alError = viewModel::reportarError,
            )
            if (estado.cargando) {
                CircularProgressIndicator(modifier = Modifier.padding(24.dp))
            } else if (estado.entregas.isEmpty()) {
                EstadoVacio(
                    titulo = "Sin entregas",
                    descripcion = "No hay entregas registradas con estos filtros.",
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(estado.entregas, key = { it.entrega.id }) { resumen ->
                        EntregaItem(resumen)
                    }
                }
            }
        }
    }
}

@Composable
private fun FiltrosEntregas(
    estado: HistorialUiState,
    textoDesde: String,
    textoHasta: String,
    alCambiarDesde: (String) -> Unit,
    alCambiarHasta: (String) -> Unit,
    alFiltrarResultado: (ResultadoEntrega?) -> Unit,
    alFiltrarConductor: (String?) -> Unit,
    alAplicarFechas: (Long?, Long?) -> Unit,
    alLimpiar: () -> Unit,
    alError: (String) -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        FiltrosResultado(estado.filtroResultado, estado.resultadosDisponibles, alFiltrarResultado)
        FiltrosConductor(estado.filtroConductorId, estado.conductores, alFiltrarConductor)
        FiltrosFecha(
            textoDesde = textoDesde,
            textoHasta = textoHasta,
            alCambiarDesde = alCambiarDesde,
            alCambiarHasta = alCambiarHasta,
            alAplicar = alAplicarFechas,
            alLimpiar = alLimpiar,
            alError = alError,
        )
    }
}

@Composable
private fun FiltrosResultado(
    filtro: ResultadoEntrega?,
    resultados: List<ResultadoEntrega>,
    alFiltrar: (ResultadoEntrega?) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = filtro == null,
            onClick = { alFiltrar(null) },
            label = { Text("Todos") },
        )
        resultados.forEach { resultado ->
            FilterChip(
                selected = filtro == resultado,
                onClick = { alFiltrar(resultado) },
                label = { Text(resultado.etiqueta) },
            )
        }
    }
}

@Composable
private fun FiltrosConductor(
    filtroId: String?,
    conductores: List<Pair<String, String>>,
    alFiltrar: (String?) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = filtroId == null,
            onClick = { alFiltrar(null) },
            label = { Text("Todos los conductores") },
        )
        conductores.forEach { (id, nombre) ->
            FilterChip(
                selected = filtroId == id,
                onClick = { alFiltrar(id) },
                label = { Text(nombre) },
            )
        }
    }
}

@Composable
private fun FiltrosFecha(
    textoDesde: String,
    textoHasta: String,
    alCambiarDesde: (String) -> Unit,
    alCambiarHasta: (String) -> Unit,
    alAplicar: (Long?, Long?) -> Unit,
    alLimpiar: () -> Unit,
    alError: (String) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = textoDesde,
                onValueChange = alCambiarDesde,
                label = { Text("Desde") },
                placeholder = { Text("yyyy-MM-dd") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = textoHasta,
                onValueChange = alCambiarHasta,
                label = { Text("Hasta") },
                placeholder = { Text("yyyy-MM-dd") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 4.dp),
        ) {
            Button(
                onClick = {
                    val desde = convertirFecha(textoDesde, "desde", alError)
                    val hasta = convertirFecha(textoHasta, "hasta", alError)
                    val fechasValidas =
                        (textoDesde.isBlank() || desde != null) &&
                            (textoHasta.isBlank() || hasta != null)
                    if (fechasValidas) {
                        alAplicar(desde, hasta)
                    }
                },
            ) { Text("Aplicar") }
            TextButton(onClick = alLimpiar, modifier = Modifier.padding(start = 8.dp)) {
                Text("Limpiar")
            }
        }
    }
}

@Composable
private fun EntregaItem(resumen: EntregaResumen) {
    val entrega = resumen.entrega
    val entregadas = entrega.cantidades.sumOf { it.entregada }
    val pendientes = entrega.cantidades.sumOf { it.pendiente }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "${resumen.conductorNombre} - ${resumen.establecimientoNombre}",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                ResultadoEntregaChip(entrega.resultado)
            }
            Text(
                text = "Fecha: ${entrega.confirmadaEnEpochSegundos.formatearFecha()}",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = "Entregadas: $entregadas | Pendientes: $pendientes",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private fun convertirFecha(
    texto: String,
    etiqueta: String,
    alError: (String) -> Unit,
): Long? {
    if (texto.isBlank()) {
        return null
    }
    return try {
        LocalDate.parse(texto).atStartOfDay(ZoneId.systemDefault()).toEpochSecond()
    } catch (e: DateTimeParseException) {
        alError("La fecha $etiqueta no es valida. Use yyyy-MM-dd.")
        null
    }
}
