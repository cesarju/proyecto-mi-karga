package bo.umsa.mikarga.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import bo.umsa.mikarga.R
import bo.umsa.mikarga.domain.model.SeccionMenu
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.ui.common.etiqueta
import bo.umsa.mikarga.ui.common.icono
import bo.umsa.mikarga.ui.components.EncabezadoSaludo
import bo.umsa.mikarga.ui.theme.Dimens

/** Barra inferior: los destinos fijos del rol y un quinto "Mas" con el resto. */
@Composable
fun BarraInferior(
    secciones: List<SeccionMenu>,
    seleccionada: SeccionMenu?,
    alSeleccionar: (SeccionMenu) -> Unit,
    alAbrirMas: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(modifier = modifier) {
        secciones.forEach { seccion ->
            NavigationBarItem(
                selected = seccion == seleccionada,
                onClick = { alSeleccionar(seccion) },
                icon = { Icon(seccion.icono(), contentDescription = null) },
                label = { Text(seccion.titulo, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
        NavigationBarItem(
            selected = false,
            onClick = alAbrirMas,
            icon = { Icon(Icons.Outlined.MoreHoriz, contentDescription = null) },
            label = { Text(stringResource(R.string.nav_mas), maxLines = 1) },
        )
    }
}

/** Hoja "Mas": secciones secundarias, cambio de tema y cierre de sesion. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HojaMas(
    usuario: Usuario,
    secciones: List<SeccionMenu>,
    modoOscuro: Boolean,
    alElegirSeccion: (SeccionMenu) -> Unit,
    alAlternarTema: () -> Unit,
    alCerrarSesion: () -> Unit,
    alCerrar: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = alCerrar) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.M)
                    .padding(bottom = Dimens.L),
        ) {
            EncabezadoSaludo(nombre = usuario.nombre, subtitulo = usuario.rol.etiqueta())
            HorizontalDivider(modifier = Modifier.padding(vertical = Dimens.S))
            secciones.forEach { seccion ->
                ItemMas(seccion.icono(), seccion.titulo) { alElegirSeccion(seccion) }
            }
            if (secciones.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = Dimens.S))
            }
            ItemMas(
                icono = if (modoOscuro) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                texto =
                    stringResource(
                        if (modoOscuro) R.string.tema_cambiar_a_claro else R.string.tema_cambiar_a_oscuro,
                    ),
                alPulsar = alAlternarTema,
            )
            ItemMas(Icons.Outlined.Logout, stringResource(R.string.accion_cerrar_sesion), alCerrarSesion)
        }
    }
}

@Composable
private fun ItemMas(
    icono: ImageVector,
    texto: String,
    alPulsar: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(texto) },
        leadingContent = { Icon(icono, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.heightIn(min = Dimens.AreaTactil).clickable(onClick = alPulsar),
    )
}
