package bo.umsa.mikarga.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import bo.umsa.mikarga.ui.theme.Dimens

/** Indicador de carga centrado, con descripcion para lectores de pantalla. */
@Composable
fun CargandoCentrado(
    descripcion: String,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.Xl)
                .semantics { contentDescription = descripcion },
    ) {
        CircularProgressIndicator()
    }
}
