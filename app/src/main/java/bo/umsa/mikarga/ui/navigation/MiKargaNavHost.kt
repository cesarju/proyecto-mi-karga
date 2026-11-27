package bo.umsa.mikarga.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import bo.umsa.mikarga.domain.model.PermisosRol
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.ui.screens.adminusers.AdminUsersScreen
import bo.umsa.mikarga.ui.screens.forgot.ForgotPasswordScreen
import bo.umsa.mikarga.ui.screens.home.RoleHomeScreen
import bo.umsa.mikarga.ui.screens.login.LoginScreen
import bo.umsa.mikarga.ui.screens.session.EstadoSesion
import bo.umsa.mikarga.ui.screens.session.SessionViewModel
import bo.umsa.mikarga.ui.screens.splash.SplashScreen

/**
 * Grafo principal. La sesion decide que flujo se muestra: splash mientras se
 * restaura, login/recuperacion sin sesion y el inicio por rol con sesion.
 */
@Composable
fun MiKargaNavHost(viewModel: SessionViewModel = hiltViewModel()) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    when (val actual = estado) {
        EstadoSesion.Inicializando -> SplashScreen()
        EstadoSesion.SinSesion -> AuthNavHost()
        is EstadoSesion.ConSesion ->
            AppNavHost(
                sesion = actual.sesion,
                alCerrarSesion = viewModel::cerrarSesion,
            )
    }
}

@Composable
private fun AuthNavHost() {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = Destinos.LOGIN,
    ) {
        composable(Destinos.LOGIN) {
            LoginScreen(
                alRecuperarContrasena = { navController.navigate(Destinos.RECUPERAR) },
            )
        }
        composable(Destinos.RECUPERAR) {
            ForgotPasswordScreen(
                alVolver = { navController.popBackStack() },
            )
        }
    }
}

@Composable
private fun AppNavHost(
    sesion: Sesion,
    alCerrarSesion: () -> Unit,
) {
    val navController = rememberNavController()
    val puedeGestionarUsuarios = PermisosRol.puedeGestionarUsuarios(sesion.usuario.rol)

    NavHost(
        navController = navController,
        startDestination = Destinos.HOME,
    ) {
        composable(Destinos.HOME) {
            RoleHomeScreen(
                sesion = sesion,
                alCerrarSesion = alCerrarSesion,
                alAbrirUsuarios = {
                    if (puedeGestionarUsuarios) {
                        navController.navigate(Destinos.USUARIOS_ADMIN)
                    }
                },
            )
        }
        composable(Destinos.USUARIOS_ADMIN) {
            if (puedeGestionarUsuarios) {
                AdminUsersScreen(
                    uidActual = sesion.uid,
                    alVolver = { navController.popBackStack() },
                )
            } else {
                // Defensa en profundidad: un usuario sin rol admin nunca ve la pantalla.
                LaunchedEffect(Unit) { navController.popBackStack() }
            }
        }
    }
}
