package bo.umsa.mikarga.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import bo.umsa.mikarga.domain.model.PermisosRol
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.SeccionMenu
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.ui.screens.adminusers.AdminUsersScreen
import bo.umsa.mikarga.ui.screens.cargas.CargasScreen
import bo.umsa.mikarga.ui.screens.establecimientos.EstablecimientosScreen
import bo.umsa.mikarga.ui.screens.forgot.ForgotPasswordScreen
import bo.umsa.mikarga.ui.screens.home.RoleHomeScreen
import bo.umsa.mikarga.ui.screens.login.LoginScreen
import bo.umsa.mikarga.ui.screens.micarga.MiCargaScreen
import bo.umsa.mikarga.ui.screens.pedidos.PedidosScreen
import bo.umsa.mikarga.ui.screens.productos.ProductosScreen
import bo.umsa.mikarga.ui.screens.rutas.PreviewRutaScreen
import bo.umsa.mikarga.ui.screens.rutas.RecorridoScreen
import bo.umsa.mikarga.ui.screens.session.EstadoSesion
import bo.umsa.mikarga.ui.screens.session.SessionViewModel
import bo.umsa.mikarga.ui.screens.splash.SplashScreen
import bo.umsa.mikarga.ui.screens.supervision.SupervisionScreen
import bo.umsa.mikarga.ui.screens.vehiculos.VehiculosScreen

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
    val rol = sesion.usuario.rol

    NavHost(
        navController = navController,
        startDestination = Destinos.HOME,
    ) {
        composable(Destinos.HOME) {
            RoleHomeScreen(
                sesion = sesion,
                alCerrarSesion = alCerrarSesion,
                alAbrirSeccion = { seccion ->
                    val ruta = rutaDe(seccion)
                    if (ruta != null && PermisosRol.tieneSeccion(rol, seccion)) {
                        navController.navigate(ruta)
                    }
                },
            )
        }
        composable(Destinos.USUARIOS_ADMIN) {
            if (PermisosRol.puedeGestionarUsuarios(rol)) {
                AdminUsersScreen(
                    uidActual = sesion.uid,
                    alVolver = { navController.popBackStack() },
                )
            } else {
                VolverSiNoAutorizado(navController)
            }
        }
        composable(Destinos.TIENDAS) {
            if (PermisosRol.tieneSeccion(rol, SeccionMenu.TIENDAS)) {
                EstablecimientosScreen(
                    alVolver = { navController.popBackStack() },
                    puedeGestionar = PermisosRol.puedeGestionar(rol, SeccionMenu.TIENDAS),
                )
            } else {
                VolverSiNoAutorizado(navController)
            }
        }
        composable(Destinos.PRODUCTOS) {
            if (PermisosRol.tieneSeccion(rol, SeccionMenu.PRODUCTOS)) {
                ProductosScreen(
                    alVolver = { navController.popBackStack() },
                    puedeGestionar = PermisosRol.puedeGestionar(rol, SeccionMenu.PRODUCTOS),
                )
            } else {
                VolverSiNoAutorizado(navController)
            }
        }
        composable(Destinos.VEHICULOS) {
            if (PermisosRol.tieneSeccion(rol, SeccionMenu.VEHICULOS)) {
                VehiculosScreen(
                    alVolver = { navController.popBackStack() },
                    puedeGestionar = PermisosRol.puedeGestionar(rol, SeccionMenu.VEHICULOS),
                )
            } else {
                VolverSiNoAutorizado(navController)
            }
        }
        composable(Destinos.PEDIDOS) {
            if (PermisosRol.tieneSeccion(rol, SeccionMenu.PEDIDOS)) {
                PedidosScreen(
                    alVolver = { navController.popBackStack() },
                    storeId = null,
                    esTienda = false,
                )
            } else {
                VolverSiNoAutorizado(navController)
            }
        }
        composable(Destinos.CARGAS) {
            if (PermisosRol.tieneSeccion(rol, SeccionMenu.CARGAS)) {
                CargasScreen(alVolver = { navController.popBackStack() })
            } else {
                VolverSiNoAutorizado(navController)
            }
        }
        composable(Destinos.MIS_PEDIDOS) {
            val storeId = sesion.usuario.storeId
            if (PermisosRol.tieneSeccion(rol, SeccionMenu.MIS_PEDIDOS) && storeId != null) {
                PedidosScreen(
                    alVolver = { navController.popBackStack() },
                    storeId = storeId,
                    esTienda = true,
                )
            } else {
                VolverSiNoAutorizado(navController)
            }
        }
        composable(Destinos.MI_CARGA) {
            if (PermisosRol.tieneSeccion(rol, SeccionMenu.MI_CARGA)) {
                MiCargaScreen(
                    conductorId = sesion.uid,
                    alVolver = { navController.popBackStack() },
                )
            } else {
                VolverSiNoAutorizado(navController)
            }
        }
        a2Destinations(navController, sesion, rol)
    }
}

/** Destinos incorporados en la fase A2, agrupados para mantener el grafo legible. */
private fun NavGraphBuilder.a2Destinations(
    navController: NavController,
    sesion: Sesion,
    rol: Rol,
) {
    composable(Destinos.RUTA_PREVIEW) {
        if (PermisosRol.tieneSeccion(rol, SeccionMenu.RUTAS)) {
            PreviewRutaScreen(alVolver = { navController.popBackStack() })
        } else {
            VolverSiNoAutorizado(navController)
        }
    }
    composable(Destinos.RECORRIDO) {
        if (PermisosRol.tieneSeccion(rol, SeccionMenu.MI_RUTA)) {
            RecorridoScreen(
                conductorId = sesion.uid,
                alVolver = { navController.popBackStack() },
            )
        } else {
            VolverSiNoAutorizado(navController)
        }
    }
    composable(Destinos.SUPERVISION) {
        if (PermisosRol.tieneSeccion(rol, SeccionMenu.SUPERVISION)) {
            SupervisionScreen(alVolver = { navController.popBackStack() })
        } else {
            VolverSiNoAutorizado(navController)
        }
    }
}

/** Mapeo de secciones del menu a rutas implementadas. */
private fun rutaDe(seccion: SeccionMenu): String? =
    when (seccion) {
        SeccionMenu.USUARIOS -> Destinos.USUARIOS_ADMIN
        SeccionMenu.TIENDAS -> Destinos.TIENDAS
        SeccionMenu.PRODUCTOS -> Destinos.PRODUCTOS
        SeccionMenu.VEHICULOS -> Destinos.VEHICULOS
        SeccionMenu.PEDIDOS -> Destinos.PEDIDOS
        SeccionMenu.CARGAS -> Destinos.CARGAS
        SeccionMenu.MIS_PEDIDOS -> Destinos.MIS_PEDIDOS
        SeccionMenu.MI_CARGA -> Destinos.MI_CARGA
        SeccionMenu.RUTAS -> Destinos.RUTA_PREVIEW
        SeccionMenu.SUPERVISION -> Destinos.SUPERVISION
        SeccionMenu.MI_RUTA -> Destinos.RECORRIDO
        else -> null
    }

/** Defensa en profundidad: un rol sin permiso vuelve al inicio. */
@Composable
private fun VolverSiNoAutorizado(navController: NavController) {
    LaunchedEffect(Unit) { navController.popBackStack() }
}
