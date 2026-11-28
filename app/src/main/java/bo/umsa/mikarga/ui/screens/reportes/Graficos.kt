package bo.umsa.mikarga.ui.screens.reportes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.domain.model.ConteoEntregas
import java.util.Locale

/** Anillo de distribucion de resultados dibujado sin librerias de graficos. */
@Composable
fun GraficoAnillo(
    conteo: ConteoEntregas,
    modifier: Modifier = Modifier,
) {
    val colores =
        ColoresGrafico(
            completadas = MaterialTheme.colorScheme.primary,
            parciales = MaterialTheme.colorScheme.tertiary,
            fallidas = MaterialTheme.colorScheme.error,
            pendientes = MaterialTheme.colorScheme.surfaceVariant,
        )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(TAMANO_ANILLO.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val diametro = size.minDimension * FACTOR_DIAMETRO
                val origen = Offset((size.width - diametro) / 2f, (size.height - diametro) / 2f)
                val area = Size(diametro, diametro)
                val grosor = diametro * FACTOR_GROSOR
                val total = conteo.total
                if (total == 0) {
                    drawArc(
                        color = colores.pendientes,
                        startAngle = 0f,
                        sweepAngle = ANGULO_COMPLETO,
                        useCenter = false,
                        topLeft = origen,
                        size = area,
                        style = Stroke(width = grosor),
                    )
                } else {
                    val segmentos =
                        listOf(
                            conteo.completadas to colores.completadas,
                            conteo.parciales to colores.parciales,
                            conteo.fallidas to colores.fallidas,
                            conteo.pendientes to colores.pendientes,
                        )
                    var angulo = ANGULO_INICIAL
                    segmentos.forEach { (cantidad, color) ->
                        val barrido = ANGULO_COMPLETO * cantidad / total
                        if (barrido > 0f) {
                            drawArc(
                                color = color,
                                startAngle = angulo,
                                sweepAngle = barrido,
                                useCenter = false,
                                topLeft = origen,
                                size = area,
                                style = Stroke(width = grosor),
                            )
                            angulo += barrido
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = conteo.total.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "entregas",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LeyendaAnillo(conteo, colores)
    }
}

/** Barras horizontales normalizadas al mayor valor de la serie. */
@Composable
fun GraficoBarras(
    valores: List<Pair<String, Number>>,
    modifier: Modifier = Modifier,
) {
    val maximo = valores.maxOfOrNull { it.second.toDouble() }?.takeIf { it > 0.0 } ?: 1.0
    val colorBarra = MaterialTheme.colorScheme.primary
    val colorEje = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        if (valores.isEmpty()) {
            Text(
                text = "Sin datos para mostrar.",
                style = MaterialTheme.typography.bodySmall,
                color = colorEje,
            )
        } else {
            Canvas(modifier = Modifier.fillMaxWidth().height(ALTURA_BARRAS.dp)) {
                val espacio = size.width / valores.size
                val anchoBarra = espacio * FACTOR_ANCHO_BARRA
                val lineaBase = size.height - MARGEN_BASE
                val alturaUtil = lineaBase - MARGEN_SUPERIOR
                drawLine(
                    color = colorEje,
                    start = Offset(0f, lineaBase),
                    end = Offset(size.width, lineaBase),
                    strokeWidth = GROSOR_EJE,
                )
                valores.forEachIndexed { indice, par ->
                    val valor = par.second
                    val normalizado = (valor.toDouble() / maximo).toFloat().coerceIn(0f, 1f)
                    val altura = normalizado * alturaUtil
                    val izquierda = espacio * indice + (espacio - anchoBarra) / 2f
                    drawRect(
                        color = colorBarra,
                        topLeft = Offset(izquierda, lineaBase - altura),
                        size = Size(anchoBarra, altura),
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                valores.forEach { (nombre, valor) ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = nombre,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorEje,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = valor.etiquetaNumero(),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LeyendaAnillo(
    conteo: ConteoEntregas,
    colores: ColoresGrafico,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(top = 8.dp),
    ) {
        EntradaLeyenda("Completadas", conteo.completadas, colores.completadas)
        EntradaLeyenda("Parciales", conteo.parciales, colores.parciales)
        EntradaLeyenda("Fallidas", conteo.fallidas, colores.fallidas)
        EntradaLeyenda("Pendientes", conteo.pendientes, colores.pendientes)
    }
}

@Composable
private fun EntradaLeyenda(
    texto: String,
    cantidad: Int,
    color: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier =
                Modifier
                    .size(8.dp)
                    .background(color, CircleShape),
        )
        Text(
            text = texto,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 6.dp).weight(1f),
        )
        Text(text = cantidad.toString(), style = MaterialTheme.typography.labelMedium)
    }
}

private data class ColoresGrafico(
    val completadas: Color,
    val parciales: Color,
    val fallidas: Color,
    val pendientes: Color,
)

private fun Number.etiquetaNumero(): String {
    val valor = toDouble()
    return if (valor % 1.0 == 0.0) {
        valor.toLong().toString()
    } else {
        "%.1f".format(Locale.US, valor)
    }
}

private const val TAMANO_ANILLO = 160
private const val FACTOR_DIAMETRO = 0.85f
private const val FACTOR_GROSOR = 0.2f
private const val ANGULO_INICIAL = -90f
private const val ANGULO_COMPLETO = 360f
private const val FACTOR_ANCHO_BARRA = 0.6f
private const val ALTURA_BARRAS = 120
private const val MARGEN_BASE = 4f
private const val MARGEN_SUPERIOR = 8f
private const val GROSOR_EJE = 2f
