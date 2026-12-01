package bo.umsa.mikarga.ui.screens.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.R

/** Andamiaje comun de las pantallas de la fase A1. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeccionScaffold(
    titulo: String,
    alVolver: () -> Unit,
    modifier: Modifier = Modifier,
    botonFlotante: (@Composable () -> Unit)? = null,
    barraInferior: (@Composable () -> Unit)? = null,
    contenido: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        floatingActionButton = { botonFlotante?.invoke() },
        bottomBar = { barraInferior?.invoke() },
        topBar = {
            TopAppBar(
                title = { Text(titulo) },
                navigationIcon = {
                    IconButton(onClick = alVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.accion_volver))
                    }
                },
            )
        },
    ) { padding -> contenido(padding) }
}

/** Mensajes de error y confirmacion con animacion suave. */
@Composable
fun Mensajes(
    error: String?,
    mensaje: String?,
    alConsumir: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(horizontal = 16.dp)) {
        AnimatedVisibility(visible = error != null) {
            if (error != null) {
                Snackbar(
                    action = { TextButton(onClick = alConsumir) { Text("Aceptar") } },
                    modifier = Modifier.padding(vertical = 4.dp),
                ) { Text(error, color = MaterialTheme.colorScheme.onErrorContainer) }
            }
        }
        AnimatedVisibility(visible = mensaje != null) {
            if (mensaje != null) {
                Snackbar(
                    action = { TextButton(onClick = alConsumir) { Text("Aceptar") } },
                    modifier = Modifier.padding(vertical = 4.dp),
                ) { Text(mensaje) }
            }
        }
    }
}
