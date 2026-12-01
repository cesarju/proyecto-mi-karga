package bo.umsa.mikarga.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Roles de color que Material 3 no trae: la advertencia (ambar). */
@Immutable
data class ColoresExtra(
    val advertencia: Color,
    val sobreAdvertencia: Color,
    val advertenciaContenedor: Color,
    val sobreAdvertenciaContenedor: Color,
)

internal val ColoresExtraClaro =
    ColoresExtra(
        advertencia = Ambar,
        sobreAdvertencia = MarronProfundo,
        advertenciaContenedor = AmbarClaro,
        sobreAdvertenciaContenedor = AmbarTexto,
    )

internal val ColoresExtraOscuro =
    ColoresExtra(
        advertencia = Ambar,
        sobreAdvertencia = MarronProfundo,
        advertenciaContenedor = AmbarOscuro,
        sobreAdvertenciaContenedor = AmbarTextoOscuro,
    )

internal val LocalColoresExtra = staticCompositionLocalOf { ColoresExtraClaro }

/** Acceso a los colores extra del tema: `MaterialTheme.coloresExtra.advertencia`. */
val MaterialTheme.coloresExtra: ColoresExtra
    @Composable
    @ReadOnlyComposable
    get() = LocalColoresExtra.current
