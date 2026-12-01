package bo.umsa.mikarga.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import bo.umsa.mikarga.ui.theme.coloresExtra

/** Tono semantico de un estado; los colores salen del tema. */
enum class TonoEstado {
    NEUTRO,
    INFO,
    EXITO,
    ADVERTENCIA,
    ERROR,
    DESTACADO,
    PELIGRO,
    INACTIVO,
}

/** Par (fondo, contenido) del tono, para chips e iconos tonales. */
@Composable
fun TonoEstado.colores(): Pair<Color, Color> {
    val esquema = MaterialTheme.colorScheme
    val extra = MaterialTheme.coloresExtra
    return when (this) {
        TonoEstado.NEUTRO -> esquema.secondaryContainer to esquema.onSecondaryContainer
        TonoEstado.INFO -> esquema.primaryContainer to esquema.onPrimaryContainer
        TonoEstado.EXITO -> esquema.tertiaryContainer to esquema.onTertiaryContainer
        TonoEstado.ADVERTENCIA -> extra.advertenciaContenedor to extra.sobreAdvertenciaContenedor
        TonoEstado.ERROR -> esquema.errorContainer to esquema.onErrorContainer
        TonoEstado.DESTACADO -> esquema.primary to esquema.onPrimary
        TonoEstado.PELIGRO -> esquema.error to esquema.onError
        TonoEstado.INACTIVO -> esquema.surfaceVariant to esquema.onSurfaceVariant
    }
}

/** Color solido del tono, para franjas laterales y barras de progreso. */
@Composable
fun TonoEstado.acento(): Color {
    val esquema = MaterialTheme.colorScheme
    return when (this) {
        TonoEstado.NEUTRO -> esquema.outline
        TonoEstado.INFO -> esquema.secondary
        TonoEstado.EXITO -> esquema.tertiary
        TonoEstado.ADVERTENCIA -> MaterialTheme.coloresExtra.advertencia
        TonoEstado.ERROR, TonoEstado.PELIGRO -> esquema.error
        TonoEstado.DESTACADO -> esquema.primary
        TonoEstado.INACTIVO -> esquema.outlineVariant
    }
}
