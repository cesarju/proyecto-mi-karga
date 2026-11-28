package bo.umsa.mikarga.ui.screens.establecimientos

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.umsa.mikarga.domain.model.Establecimiento
import bo.umsa.mikarga.ui.common.EstadoActivoChip
import bo.umsa.mikarga.ui.screens.common.ConfirmarDialogo
import bo.umsa.mikarga.ui.screens.common.EstadoVacio
import bo.umsa.mikarga.ui.screens.common.Mensajes
import bo.umsa.mikarga.ui.screens.common.SeccionScaffold

/** Lista y gestion de puntos de entrega. */
@Composable
fun EstablecimientosScreen(
    alVolver: () -> Unit,
    puedeGestionar: Boolean,
    viewModel: EstablecimientosViewModel = hiltViewModel(),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    SeccionScaffold("Establecimientos", alVolver) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Mensajes(estado.error, estado.mensaje, viewModel::consumirMensaje)
            if (puedeGestionar) {
                Button(
                    onClick = viewModel::abrirCrear,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                ) { Text("Nuevo establecimiento") }
            }
            if (estado.cargando) {
                CircularProgressIndicator(modifier = Modifier.padding(24.dp))
            } else if (estado.establecimientos.isEmpty()) {
                EstadoVacio(
                    titulo = "No hay establecimientos",
                    descripcion = "Registra la direccion y las coordenadas de un punto de entrega.",
                    icono = Icons.Outlined.Place,
                    textoAccion = if (puedeGestionar) "Nuevo establecimiento" else null,
                    alAccion = if (puedeGestionar) viewModel::abrirCrear else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(estado.establecimientos, key = { it.id }) { establecimiento ->
                        EstablecimientoItem(
                            establecimiento = establecimiento,
                            puedeGestionar = puedeGestionar,
                            alEditar = { viewModel.abrirEditar(establecimiento) },
                            alCambiarActivo = { viewModel.solicitarCambioActivo(establecimiento, !establecimiento.activo) },
                        )
                    }
                }
            }
        }
    }

    estado.formulario?.let { formulario ->
        EstablecimientoDialog(
            formulario = formulario,
            error = estado.errorFormulario,
            guardando = estado.guardando,
            alCambiarNombre = viewModel::cambiarNombre,
            alCambiarTipo = viewModel::cambiarTipo,
            alCambiarDireccion = viewModel::cambiarDireccion,
            alCambiarLatitud = viewModel::cambiarLatitud,
            alCambiarLongitud = viewModel::cambiarLongitud,
            alElegirCoordenadas = viewModel::elegirCoordenadas,
            alGuardar = viewModel::guardar,
            alCerrar = viewModel::cerrarFormulario,
        )
    }
    estado.confirmacion?.let { confirmacion ->
        ConfirmarDialogo(
            titulo = if (confirmacion.activo) "Activar establecimiento" else "Desactivar establecimiento",
            mensaje = "Se actualizara la disponibilidad de ${confirmacion.establecimiento.nombre}.",
            alConfirmar = viewModel::confirmarCambioActivo,
            alCancelar = viewModel::cancelarCambioActivo,
            textoConfirmar = if (confirmacion.activo) "Activar" else "Desactivar",
        )
    }
}

@Composable
private fun EstablecimientoItem(
    establecimiento: Establecimiento,
    puedeGestionar: Boolean,
    alEditar: () -> Unit,
    alCambiarActivo: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = establecimiento.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                EstadoActivoChip(establecimiento.activo)
            }
            Text("${establecimiento.tipo.etiqueta} · ${establecimiento.direccion}")
            Text(
                text = "Lat ${establecimiento.latitud} / Lng ${establecimiento.longitud}",
                style = MaterialTheme.typography.bodySmall,
            )
            if (puedeGestionar) {
                Row(modifier = Modifier.padding(top = 8.dp)) {
                    TextButton(onClick = alEditar) { Text("Editar") }
                    TextButton(onClick = alCambiarActivo) {
                        Text(if (establecimiento.activo) "Desactivar" else "Activar")
                    }
                }
            }
        }
    }
}
