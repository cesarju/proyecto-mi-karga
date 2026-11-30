package bo.umsa.mikarga.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val EsquemaClaro =
    lightColorScheme(
        primary = AzulPrimario,
        onPrimary = AzulSobrePrimario,
        primaryContainer = AzulContenedor,
        onPrimaryContainer = AzulSobreContenedor,
        secondary = SecundarioClaro,
        onSecondary = AzulSobrePrimario,
        secondaryContainer = SecundarioContenedorClaro,
        onSecondaryContainer = SecundarioSobreContenedorClaro,
        tertiary = TerciarioClaro,
        onTertiary = AzulSobrePrimario,
        tertiaryContainer = TerciarioContenedorClaro,
        onTertiaryContainer = TerciarioSobreContenedorClaro,
        background = FondoClaro,
        onBackground = TextoClaro,
        surface = SuperficieClaro,
        onSurface = TextoClaro,
        surfaceVariant = SuperficieVarianteClaro,
        onSurfaceVariant = TextoVarianteClaro,
        outline = BordeClaro,
        outlineVariant = BordeVarianteClaro,
        error = ErrorClaro,
        onError = AzulSobrePrimario,
        errorContainer = ErrorContenedorClaro,
        onErrorContainer = ErrorSobreContenedorClaro,
    )

private val EsquemaOscuro =
    darkColorScheme(
        primary = PrimarioOscuro,
        onPrimary = SobrePrimarioOscuro,
        primaryContainer = ContenedorPrimarioOscuro,
        onPrimaryContainer = SobreContenedorPrimarioOscuro,
        secondary = SecundarioOscuro,
        onSecondary = SobrePrimarioOscuro,
        secondaryContainer = SecundarioContenedorOscuro,
        onSecondaryContainer = SecundarioSobreContenedorOscuro,
        tertiary = TerciarioOscuro,
        onTertiary = TerciarioSobreContenedorOscuro,
        tertiaryContainer = TerciarioContenedorOscuro,
        onTertiaryContainer = TerciarioSobreContenedorOscuro,
        background = FondoOscuro,
        onBackground = TextoOscuroTema,
        surface = SuperficieOscuro,
        onSurface = TextoOscuroTema,
        surfaceVariant = SuperficieVarianteOscuro,
        onSurfaceVariant = TextoVarianteOscuro,
        outline = BordeOscuro,
        outlineVariant = BordeVarianteOscuro,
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
    MaterialTheme(
        colorScheme = if (darkTheme) EsquemaOscuro else EsquemaClaro,
        typography = MiKargaTypography,
        shapes = MiKargaShapes,
        content = content,
    )
}
