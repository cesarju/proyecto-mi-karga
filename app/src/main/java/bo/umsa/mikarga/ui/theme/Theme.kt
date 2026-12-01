package bo.umsa.mikarga.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val EsquemaClaro =
    lightColorScheme(
        primary = Marron,
        onPrimary = Crema,
        primaryContainer = Salvia,
        onPrimaryContainer = MarronProfundo,
        secondary = Oliva,
        onSecondary = MarronProfundo,
        secondaryContainer = CremaOscura,
        onSecondaryContainer = MarronTexto,
        tertiary = VerdeHoja,
        onTertiary = CremaClara,
        tertiaryContainer = VerdeClaro,
        onTertiaryContainer = VerdeProfundo,
        background = Crema,
        onBackground = MarronProfundo,
        surface = CremaClara,
        onSurface = MarronProfundo,
        surfaceVariant = CremaOscura,
        onSurfaceVariant = MarronGris,
        outline = Oliva,
        outlineVariant = Salvia,
        error = ErrorClaro,
        onError = CremaClara,
        errorContainer = ErrorContenedorClaro,
        onErrorContainer = ErrorSobreContenedorClaro,
    )

private val EsquemaOscuro =
    darkColorScheme(
        primary = Salvia,
        onPrimary = MarronProfundo,
        primaryContainer = Marron,
        onPrimaryContainer = Crema,
        secondary = Oliva,
        onSecondary = FondoOscuro,
        secondaryContainer = MarronElevado,
        onSecondaryContainer = Crema,
        tertiary = VerdeBrillante,
        onTertiary = VerdeProfundo,
        tertiaryContainer = VerdeOscuro,
        onTertiaryContainer = VerdeTextoOscuro,
        background = FondoOscuro,
        onBackground = Crema,
        surface = SuperficieOscura,
        onSurface = Crema,
        surfaceVariant = SuperficieVarianteOscura,
        onSurfaceVariant = Salvia,
        outline = Oliva,
        outlineVariant = Marron,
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
