package bo.umsa.mikarga.ui.screens.home

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import bo.umsa.mikarga.R
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.SeccionMenu
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.ui.theme.MiKargaTheme

/**
 * Inicio por rol. La navegacion entre secciones vive en la barra inferior
 * (ver [bo.umsa.mikarga.ui.navigation.BarraInferior]); aqui solo se muestra el resumen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleHomeScreen(
    sesion: Sesion,
    alAbrirSeccion: (SeccionMenu) -> Unit,
    modoOscuro: Boolean = false,
    alAlternarTema: () -> Unit = {},
    inicio: InicioUiState = InicioUiState(),
    alReintentarInicio: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = alAlternarTema) {
                        Icon(
                            imageVector = if (modoOscuro) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription =
                                stringResource(
                                    if (modoOscuro) R.string.tema_cambiar_a_claro else R.string.tema_cambiar_a_oscuro,
                                ),
                        )
                    }
                },
            )
        },
    ) { padding ->
        InicioPanel(
            usuario = sesion.usuario,
            estado = inicio,
            alReintentar = alReintentarInicio,
            alAbrirSeccion = alAbrirSeccion,
            modifier = Modifier.padding(padding),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RoleHomePreview() {
    MiKargaTheme {
        RoleHomeScreen(
            sesion =
                Sesion(
                    uid = "uid_admin_001",
                    idToken = "token",
                    refreshToken = "refresh",
                    expiraEnEpochSegundos = 0,
                    usuario =
                        Usuario(
                            id = "uid_admin_001",
                            nombre = "Administrador MiKarga",
                            username = "admin",
                            email = "admin@mikarga.bo",
                            rol = Rol.ADMIN,
                        ),
                ),
            alAbrirSeccion = {},
        )
    }
}
