package bo.umsa.mikarga.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import bo.umsa.mikarga.R
import bo.umsa.mikarga.ui.theme.Dimens
import bo.umsa.mikarga.ui.theme.MiKargaTheme

/** Iniciales (maximo dos) de un nombre, en mayusculas. */
fun iniciales(nombre: String): String =
    nombre
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(MAX_INICIALES)
        .joinToString("") { it.first().uppercase() }

private const val MAX_INICIALES = 2

/** Cabecera con avatar de iniciales, saludo personal y una accion opcional a la derecha. */
@Composable
fun EncabezadoSaludo(
    nombre: String,
    modifier: Modifier = Modifier,
    subtitulo: String? = null,
    accion: (@Composable () -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.M),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(Dimens.Avatar)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                    .clearAndSetSemantics { },
        ) {
            Text(
                text = iniciales(nombre),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.home_welcome, nombre),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitulo != null) {
                Text(
                    text = subtitulo,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        accion?.invoke()
    }
}

@Preview(showBackground = true)
@Composable
private fun EncabezadoSaludoPreview() {
    MiKargaTheme {
        EncabezadoSaludo(
            nombre = "Carlos Mamani",
            subtitulo = "Conductor",
            modifier = Modifier.size(Dimens.Xxl * 8, Dimens.Xxl * 2),
        )
    }
}
