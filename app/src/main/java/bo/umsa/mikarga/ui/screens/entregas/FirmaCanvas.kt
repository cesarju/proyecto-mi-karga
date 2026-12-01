package bo.umsa.mikarga.ui.screens.entregas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import bo.umsa.mikarga.R
import bo.umsa.mikarga.ui.theme.Dimens

/**
 * Lienzo simple de firma. Los trazos se guardan como listas de [Offset] y la
 * pantalla se encarga de convertirlos al formato del dominio.
 */
@Composable
fun FirmaCanvas(
    trazos: List<List<Offset>>,
    alCambiar: (List<List<Offset>>) -> Unit,
    modifier: Modifier = Modifier,
    alLimpiar: () -> Unit = {},
) {
    var trazosLocales by remember { mutableStateOf(trazos) }
    val descripcionZona = stringResource(R.string.entrega_firma_zona)
    LaunchedEffect(trazos) { trazosLocales = trazos }

    Column(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(ALTURA_FIRMA)
                    .semantics { contentDescription = descripcionZona }
                    .border(
                        width = Dimens.Borde,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = MaterialTheme.shapes.small,
                    ).pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { inicio ->
                                val actualizados = trazosLocales + listOf(listOf(inicio))
                                trazosLocales = actualizados
                                alCambiar(actualizados)
                            },
                            onDrag = { cambio, _ ->
                                if (trazosLocales.isNotEmpty()) {
                                    val indice = trazosLocales.lastIndex
                                    val actualizados = trazosLocales.toMutableList()
                                    actualizados[indice] = actualizados[indice] + cambio.position
                                    trazosLocales = actualizados
                                    alCambiar(actualizados)
                                }
                            },
                        )
                    },
        ) {
            val colorTrazos = MaterialTheme.colorScheme.onSurface
            Canvas(modifier = Modifier.fillMaxSize()) {
                val color = colorTrazos
                val grosor = Dimens.Xs.toPx()
                trazosLocales.forEach { trazo ->
                    if (trazo.isNotEmpty()) {
                        if (trazo.size == UNO) {
                            drawCircle(color = color, radius = grosor / DOS, center = trazo.first())
                        } else {
                            val path =
                                Path().apply {
                                    moveTo(trazo.first().x, trazo.first().y)
                                    trazo.drop(UNO).forEach { lineTo(it.x, it.y) }
                                }
                            drawPath(
                                path = path,
                                color = color,
                                style =
                                    Stroke(
                                        width = grosor,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round,
                                    ),
                            )
                        }
                    }
                }
            }
            if (trazosLocales.isEmpty() || trazosLocales.all { it.isEmpty() }) {
                Text(
                    text = stringResource(R.string.entrega_firma_aqui),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
        TextButton(
            onClick = alLimpiar,
            modifier = Modifier.align(Alignment.End),
        ) { Text(stringResource(R.string.entrega_firma_limpiar)) }
    }
}

private val ALTURA_FIRMA = Dimens.Xl * ALTURA_EN_MODULOS
private const val ALTURA_EN_MODULOS = 5
private const val UNO = 1
private const val DOS = 2
