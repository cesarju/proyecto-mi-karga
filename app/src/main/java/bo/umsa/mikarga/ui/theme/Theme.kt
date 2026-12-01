package bo.umsa.mikarga.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val EsquemaClaro =
    lightColorScheme(
        primary = AzulMedianoche,
        onPrimary = Blanco,
        primaryContainer = AzulAcero,
        onPrimaryContainer = Blanco,
        secondary = AzulAcero,
        onSecondary = Blanco,
        secondaryContainer = GrisClaro,
        onSecondaryContainer = AzulNoche,
        tertiary = Turquesa,
        onTertiary = AzulNoche,
        tertiaryContainer = TurquesaClaro,
        onTertiaryContainer = AzulNoche,
        background = GrisFondo,
        onBackground = AzulNoche,
        surface = Blanco,
        onSurface = AzulNoche,
        surfaceVariant = GrisClaro,
        onSurfaceVariant = GrisTexto,
        outline = GrisMedio,
        outlineVariant = GrisBorde,
        error = ErrorClaro,
        onError = Blanco,
        errorContainer = ErrorContenedorClaro,
        onErrorContainer = ErrorSobreContenedorClaro,
    )

private val EsquemaOscuro =
    darkColorScheme(
        primary = Turquesa,
        onPrimary = AzulNoche,
        primaryContainer = AzulAcero,
        onPrimaryContainer = Blanco,
        secondary = AzulGrisClaro,
        onSecondary = AzulNoche,
        secondaryContainer = AzulElevado,
        onSecondaryContainer = BlancoSuave,
        tertiary = Turquesa,
        onTertiary = AzulNoche,
        tertiaryContainer = TurquesaOscuro,
        onTertiaryContainer = TurquesaClaro,
        background = AzulNoche,
        onBackground = BlancoSuave,
        surface = AzulMedianoche,
        onSurface = BlancoSuave,
        surfaceVariant = AzulElevado,
        onSurfaceVariant = GrisTextoOscuro,
        outline = GrisMedio,
        outlineVariant = AzulAcero,
        error = ErrorOscuro,
        onError = ErrorSobreOscuro,
        errorContainer = ErrorContenedorOscuro,
        onErrorContainer = ErrorSobreContenedorOscuro,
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
    CompositionLocalProvider(LocalColoresExtra provides if (darkTheme) ColoresExtraOscuro else ColoresExtraClaro) {
        MaterialTheme(
            colorScheme = if (darkTheme) EsquemaOscuro else EsquemaClaro,
            typography = MiKargaTypography,
            shapes = MiKargaShapes,
            content = content,
        )
    }
}
