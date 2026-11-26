package bo.umsa.mikarga.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val ColorFondoOscuro =
    androidx.compose.ui.graphics
        .Color(0xFF101418)
private val ColorSuperficieOscura =
    androidx.compose.ui.graphics
        .Color(0xFF1A1F24)

private val EsquemaClaro =
    lightColorScheme(
        primary = AzulOscuro,
        onPrimary = Blanco,
        primaryContainer = AzulClaro,
        onPrimaryContainer = AzulOscuro,
        secondary = AzulMedio,
        onSecondary = Blanco,
        secondaryContainer = AzulClaro,
        onSecondaryContainer = AzulOscuro,
        background = AzulSuperficie,
        onBackground = TextoOscuro,
        surface = Blanco,
        onSurface = TextoOscuro,
        onSurfaceVariant = TextoSecundario,
        error = RojoError,
        onError = Blanco,
    )

private val EsquemaOscuro =
    darkColorScheme(
        primary = AzulClaro,
        onPrimary = AzulOscuro,
        primaryContainer = AzulMedio,
        onPrimaryContainer = Blanco,
        secondary = AzulClaro,
        onSecondary = AzulOscuro,
        background = ColorFondoOscuro,
        onBackground = Blanco,
        surface = ColorSuperficieOscura,
        onSurface = Blanco,
        error = RojoError,
        onError = Blanco,
    )

/**
 * Tema Material 3 de MiKarga.
 * Se desactiva el color dinamico para respetar la paleta corporativa.
 */
@Composable
fun MiKargaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) EsquemaOscuro else EsquemaClaro,
        typography = MiKargaTypography,
        content = content,
    )
}
