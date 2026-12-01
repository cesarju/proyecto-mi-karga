package bo.umsa.mikarga.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import bo.umsa.mikarga.ui.theme.Dimens

/** Fila desplazable de filtros: "Todos" mas una opcion por valor, con check en la activa. */
@Composable
fun <T> FiltrosChips(
    opciones: List<T>,
    seleccionada: T?,
    etiqueta: (T) -> String,
    textoTodos: String,
    alCambiar: (T?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Dimens.S),
        modifier =
            modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Dimens.M, vertical = Dimens.S),
    ) {
        ChipFiltro(textoTodos, seleccionada == null) { alCambiar(null) }
        opciones.forEach { opcion ->
            ChipFiltro(etiqueta(opcion), seleccionada == opcion) { alCambiar(opcion) }
        }
    }
}

@Composable
private fun ChipFiltro(
    texto: String,
    activo: Boolean,
    alPulsar: () -> Unit,
) {
    FilterChip(
        selected = activo,
        onClick = alPulsar,
        label = { Text(texto) },
        leadingIcon =
            if (activo) {
                { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(Dimens.M)) }
            } else {
                null
            },
    )
}
