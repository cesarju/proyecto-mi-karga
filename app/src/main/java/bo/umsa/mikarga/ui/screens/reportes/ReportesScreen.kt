package bo.umsa.mikarga.ui.screens.reportes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.domain.model.ReporteGeneral
import bo.umsa.mikarga.domain.model.ReporteRecorrido
import bo.umsa.mikarga.ui.common.avanceRuta
import bo.umsa.mikarga.ui.common.formatearEta
import bo.umsa.mikarga.ui.common.formatearKm
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold

/** Reporte de gestion con graficos, totales y detalle por recorrido. */
@Composable
fun ReportesScreen(
    alVolver: () -> Unit,
    viewModel: ReportesViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.cargar() }

    SeccionScaffold("Reportes", alVolver) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, null, viewModel::limpiarError)
            if (estado.cargando) {
                CircularProgressIndicator(modifier = Modifier.padding(24.dp))
            } else {
                estado.reporte?.let { ReportesContenido(reporte = it) }
                    ?: EstadoVacio(
                        titulo = "Sin reporte disponible",
                        descripcion = "No se pudo generar el resumen de entregas.",
                        modifier = Modifier.fillMaxWidth(),
                    )
            }
        }
    }
}

@Composable
private fun ReportesContenido(reporte: ReporteGeneral) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
    ) {
        Text("Resumen general", style = MaterialTheme.typography.titleMedium)
        TarjetasResumen(reporte)
        Text("Distribucion de entregas", style = MaterialTheme.typography.titleMedium)
        GraficoAnillo(reporte.conteos)
        Text(
            text = "Entregas completadas por conductor",
            style = MaterialTheme.typography.titleMedium,
        )
        GraficoBarras(reporte.conductores.map { it.nombre to it.completadas })
        Text("Distancia por conductor (km)", style = MaterialTheme.typography.titleMedium)
        GraficoBarras(reporte.conductores.map { it.nombre to it.distanciaKm })
        Text("Detalle por recorrido", style = MaterialTheme.typography.titleMedium)
        reporte.recorridos.forEach { recorrido -> RecorridoItem(recorrido) }
    }
}

@Composable
private fun TarjetasResumen(reporte: ReporteGeneral) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TarjetaResumen(
                titulo = "Completadas",
                valor = reporte.conteos.completadas.toString(),
                modifier = Modifier.weight(1f),
            )
            TarjetaResumen(
                titulo = "Pendientes",
                valor = reporte.conteos.pendientes.toString(),
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TarjetaResumen(
                titulo = "Parciales",
                valor = reporte.conteos.parciales.toString(),
                modifier = Modifier.weight(1f),
            )
            TarjetaResumen(
                titulo = "Fallidas",
                valor = reporte.conteos.fallidas.toString(),
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TarjetaResumen(
                titulo = "Distancia total",
                valor = reporte.distanciaTotalKm.formatearKm(),
                modifier = Modifier.weight(1f),
            )
            TarjetaResumen(
                titulo = "Tiempo total",
                valor = reporte.tiempoTotalMinutos.formatearEta(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TarjetaResumen(
    titulo: String,
    valor: String,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = titulo,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = valor, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun RecorridoItem(recorrido: ReporteRecorrido) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Text(
                text = "${recorrido.conductorNombre} - ${recorrido.cargaId}",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = "Distancia: ${recorrido.distanciaKm.formatearKm()}",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = "Duracion: ${recorrido.duracionMinutos.formatearEta()}",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = "Entregadas: ${recorrido.entregadas}/${recorrido.totalParadas}",
                style = MaterialTheme.typography.bodySmall,
            )
            LinearProgressIndicator(
                progress = { avanceRuta(recorrido.entregadas, recorrido.totalParadas) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
