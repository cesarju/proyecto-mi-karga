package bo.umsa.mikarga.ui.screens.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.domain.model.ResultadoRecalculo
import bo.umsa.mikarga.ui.common.etiqueta
import bo.umsa.mikarga.ui.common.formatearEta
import bo.umsa.mikarga.ui.screens.rutas.VelocidadSimulacion

/** Panel plegable del simulador: visible solo en el flavor demo. */
@Composable
fun SimuladorMenu(
    conectado: Boolean,
    alSimularDesvio: () -> Unit,
    alSimularTrafico: () -> Unit,
    alCambiarConexion: (Boolean) -> Unit,
    alElegirAlternativa: (() -> Unit)? = null,
    velocidad: VelocidadSimulacion? = null,
    alCambiarVelocidad: ((VelocidadSimulacion) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var abierto by rememberSaveable { mutableStateOf(false) }
    TextButton(
        onClick = { abierto = true },
        modifier = modifier.height(36.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        Icon(Icons.Filled.MoreVert, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(2.dp))
        Text("Simulación", style = MaterialTheme.typography.labelSmall)
    }
    DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
        DropdownMenuItem(
            text = { Text("Simular desvío de ruta") },
            onClick = {
                abierto = false
                alSimularDesvio()
            },
        )
        DropdownMenuItem(
            text = { Text("Simular tráfico intenso") },
            onClick = {
                abierto = false
                alSimularTrafico()
            },
        )
        if (alElegirAlternativa != null) {
            DropdownMenuItem(
                text = { Text("Elegir ruta alternativa") },
                onClick = {
                    abierto = false
                    alElegirAlternativa()
                },
            )
        }
        DropdownMenuItem(
            text = { Text(if (conectado) "Simular pérdida de conexión" else "Reactivar conexión") },
            onClick = {
                abierto = false
                alCambiarConexion(!conectado)
            },
        )
        if (velocidad != null && alCambiarVelocidad != null) {
            DropdownMenuItem(text = { Text("Velocidad de simulación") }, enabled = false, onClick = {})
            VelocidadSimulacion.entries.forEach { opcion ->
                DropdownMenuItem(
                    text = { Text(opcion.etiqueta) },
                    trailingIcon = {
                        if (opcion == velocidad) {
                            Icon(Icons.Filled.Check, contentDescription = "Seleccionada")
                        }
                    },
                    onClick = {
                        abierto = false
                        alCambiarVelocidad(opcion)
                    },
                )
            }
        }
    }
}

/** Tarjeta con el tiempo del ultimo recalculo y el objetivo de 5 segundos. */
@Composable
fun TarjetaRecalculo(
    recalculo: ResultadoRecalculo?,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Último recálculo", style = MaterialTheme.typography.titleMedium)
            if (recalculo == null) {
                Text("Aún no se recalculó la ruta.", style = MaterialTheme.typography.bodySmall)
            } else {
                Text("Motivo: ${recalculo.motivo.etiqueta()}", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Ruta actualizada en ${recalculo.tiempoMs} ms",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    if (recalculo.cumpleObjetivo) {
                        "Cumple el objetivo de 5 s (ETA ${recalculo.ruta.etaTotalMinutos.formatearEta()})"
                    } else {
                        "No cumple el objetivo de 5 s"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/** Contador de registros pendientes con transicion animada al volver a cero. */
@Composable
fun ContadorPendientes(
    conectado: Boolean,
    pendientes: Int,
    modifier: Modifier = Modifier,
) {
    if (!conectado) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Sin conexión, guardando localmente")
                AnimatedContent(
                    targetState = pendientes,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "contador-pendientes",
                ) { total ->
                    Text("$total registros pendientes")
                }
            }
        }
    } else if (pendientes == 0) {
        Text(
            "Sin registros pendientes",
            style = MaterialTheme.typography.bodySmall,
            modifier = modifier,
        )
    }
}
