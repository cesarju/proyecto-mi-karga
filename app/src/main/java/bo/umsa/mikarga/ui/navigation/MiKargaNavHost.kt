package bo.umsa.mikarga.ui.navigation

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import bo.umsa.mikarga.domain.model.PantallaNotificacion
import bo.umsa.mikarga.domain.model.PermisosRol
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.SeccionMenu
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.ui.screens.adminusers.AdminUsersScreen
import bo.umsa.mikarga.ui.screens.cargas.CargasScreen
import bo.umsa.mikarga.ui.screens.entregas.EntregaScreen
import bo.umsa.mikarga.ui.screens.establecimientos.EstablecimientosScreen
import bo.umsa.mikarga.ui.screens.forgot.ForgotPasswordScreen
import bo.umsa.mikarga.ui.screens.historial.HistorialEntregasScreen
import bo.umsa.mikarga.ui.screens.home.HomeViewModel
import bo.umsa.mikarga.ui.screens.home.RoleHomeScreen
import bo.umsa.mikarga.ui.screens.incidencias.IncidenciasScreen
import bo.umsa.mikarga.ui.screens.login.LoginScreen
import bo.umsa.mikarga.ui.screens.micarga.MiCargaScreen
import bo.umsa.mikarga.ui.screens.notificaciones.NotificacionesScreen
import bo.umsa.mikarga.ui.screens.pedidos.PedidosScreen
import bo.umsa.mikarga.ui.screens.productos.ProductosScreen
import bo.umsa.mikarga.ui.screens.recepcion.RecepcionScreen
import bo.umsa.mikarga.ui.screens.reportes.ReportesScreen
import bo.umsa.mikarga.ui.screens.rutas.PreviewRutaScreen
import bo.umsa.mikarga.ui.screens.rutas.RecorridoScreen
import bo.umsa.mikarga.ui.screens.session.EstadoSesion
import bo.umsa.mikarga.ui.screens.session.SessionViewModel
import bo.umsa.mikarga.ui.screens.splash.SplashScreen
import bo.umsa.mikarga.ui.screens.supervision.SupervisionScreen
import bo.umsa.mikarga.ui.screens.tema.TemaViewModel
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
            ForgotPasswordScreen(alVolver = { navController.popBackStack() })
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
    val temaViewModel: TemaViewModel = hiltViewModel()
    val modoTema by temaViewModel.modo.collectAsStateWithLifecycle()
    val sistemaOscuro = isSystemInDarkTheme()

    val entradaActual by navController.currentBackStackEntryAsState()
    val rutaActual = entradaActual?.destination?.route
    val inferiores = remember(rol) { PermisosRol.seccionesInferiores(rol) }
    val seleccionada = inferiores.firstOrNull { rutaBarra(it) == rutaActual }
    var mostrarMas by rememberSaveable { mutableStateOf(false) }

    val irASeccion: (SeccionMenu) -> Unit = { seccion ->
        val ruta = rutaBarra(seccion)
        if (ruta != null && PermisosRol.tieneSeccion(rol, seccion)) {
            navController.navigate(ruta) {
                launchSingleTop = true
                if (seccion in inferiores) {
                    popUpTo(Destinos.HOME) { saveState = true }
                    restoreState = true
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (seleccionada != null) {
                BarraInferior(
                    secciones = inferiores,
                    seleccionada = seleccionada,
                    alSeleccionar = irASeccion,
                    alAbrirMas = { mostrarMas = true },
                )
            }
        },
    ) { padding ->
        NavHost(
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            navController = navController,
            startDestination = Destinos.HOME,
        ) {
            rutasApp(sesion, navController, irASeccion, modoTema.esOscuro(sistemaOscuro)) {
                temaViewModel.alternar(sistemaOscuro)
            }
        }
    }
    if (mostrarMas) {
        HojaMas(
            usuario = sesion.usuario,
            secciones = PermisosRol.seccionesMas(rol).filter { rutaBarra(it) != null },
            modoOscuro = modoTema.esOscuro(sistemaOscuro),
            alElegirSeccion = {
                mostrarMas = false
                irASeccion(it)
            },
            alAlternarTema = { temaViewModel.alternar(sistemaOscuro) },
            alCerrarSesion = {
                mostrarMas = false
                alCerrarSesion()
            },
            alCerrar = { mostrarMas = false },
        )
    }
}

@Suppress("LongMethod")
private fun NavGraphBuilder.rutasApp(
    sesion: Sesion,
    navController: NavController,
    irASeccion: (SeccionMenu) -> Unit,
    modoOscuro: Boolean,
    alAlternarTema: () -> Unit,
) {
    val rol = sesion.usuario.rol
    composable(Destinos.HOME) {
        val homeViewModel: HomeViewModel = hiltViewModel()
        val inicio by homeViewModel.estado.collectAsStateWithLifecycle()
        LaunchedEffect(sesion.uid) { homeViewModel.cargar(sesion.usuario) }
        RoleHomeScreen(
            sesion = sesion,
            modoOscuro = modoOscuro,
            alAlternarTema = alAlternarTema,
            inicio = inicio,
            alReintentarInicio = { homeViewModel.cargar(sesion.usuario) },
            alAbrirSeccion = irASeccion,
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
    composable(
        route = Destinos.MI_CARGA,
        deepLinks =
            listOf(
                navDeepLink { uriPattern = "mikarga://notificacion/CARGA/{entidadId}" },
            ),
    ) {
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
    a3Destinations(navController, sesion, rol)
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
    composable(
        route = Destinos.RECORRIDO,
        deepLinks =
            listOf(
                navDeepLink { uriPattern = "mikarga://notificacion/RUTA/{entidadId}" },
            ),
    ) {
        if (PermisosRol.tieneSeccion(rol, SeccionMenu.MI_RUTA)) {
            RecorridoScreen(
                conductorId = sesion.uid,
                alVolver = { navController.popBackStack() },
                alRegistrarEntrega = { rutaId, paradaId ->
                    navController.navigate(Destinos.entrega(rutaId, paradaId))
                },
            )
        } else {
            VolverSiNoAutorizado(navController)
        }
    }
    composable(
        route = Destinos.SUPERVISION,
        deepLinks =
            listOf(
                navDeepLink { uriPattern = "mikarga://notificacion/SUPERVISION/{entidadId}" },
            ),
    ) {
        if (PermisosRol.tieneSeccion(rol, SeccionMenu.SUPERVISION)) {
            SupervisionScreen(alVolver = { navController.popBackStack() })
        } else {
            VolverSiNoAutorizado(navController)
        }
    }
}

/** Destinos de cierre del prototipo: entrega, incidencias, recepcion y reportes. */
private fun NavGraphBuilder.a3Destinations(
    navController: NavController,
    sesion: Sesion,
    rol: Rol,
) {
    composable(
        route = Destinos.ENTREGA,
        arguments =
            listOf(
                navArgument("rutaId") { type = NavType.StringType },
                navArgument("paradaId") { type = NavType.StringType },
            ),
    ) { entrada ->
        val rutaId = entrada.arguments?.getString("rutaId").orEmpty()
        val paradaId = entrada.arguments?.getString("paradaId").orEmpty()
        if (PermisosRol.tieneSeccion(rol, SeccionMenu.MI_RUTA)) {
            EntregaScreen(
                conductorId = sesion.uid,
                rutaId = rutaId,
                paradaId = paradaId,
                alVolver = { navController.popBackStack() },
                alTerminar = { navController.popBackStack() },
            )
        } else {
            VolverSiNoAutorizado(navController)
        }
    }
    composable(
        route = Destinos.ENTREGAS,
        deepLinks =
            listOf(
                navDeepLink { uriPattern = "mikarga://notificacion/HISTORIAL/{entidadId}" },
            ),
    ) {
        if (PermisosRol.tieneSeccion(rol, SeccionMenu.ENTREGAS)) {
            HistorialEntregasScreen(alVolver = { navController.popBackStack() })
        } else {
            VolverSiNoAutorizado(navController)
        }
    }
    composable(
        route = Destinos.INCIDENCIAS,
        deepLinks =
            listOf(
                navDeepLink { uriPattern = "mikarga://notificacion/INCIDENCIAS/{entidadId}" },
            ),
    ) {
        if (PermisosRol.tieneSeccion(rol, SeccionMenu.INCIDENCIAS)) {
            IncidenciasScreen(alVolver = { navController.popBackStack() })
        } else {
            VolverSiNoAutorizado(navController)
        }
    }
    composable(Destinos.MIS_ENTREGAS) {
        val storeId = sesion.usuario.storeId
        if (PermisosRol.tieneSeccion(rol, SeccionMenu.MIS_ENTREGAS) && storeId != null) {
            RecepcionScreen(
                storeId = storeId,
                alVolver = { navController.popBackStack() },
            )
        } else {
            VolverSiNoAutorizado(navController)
        }
    }
    composable(Destinos.NOTIFICACIONES) {
        if (PermisosRol.tieneSeccion(rol, SeccionMenu.NOTIFICACIONES)) {
            NotificacionesScreen(
                alVolver = { navController.popBackStack() },
                alAbrir = { pantalla, _ ->
                    val destino =
                        when (pantalla) {
                            PantallaNotificacion.CARGA -> Destinos.MI_CARGA
                            PantallaNotificacion.RUTA -> Destinos.RECORRIDO
                            PantallaNotificacion.INCIDENCIAS -> Destinos.INCIDENCIAS
                            PantallaNotificacion.HISTORIAL -> Destinos.ENTREGAS
                            PantallaNotificacion.SUPERVISION -> Destinos.SUPERVISION
                        }
                    navController.navigate(destino)
                },
            )
        } else {
            VolverSiNoAutorizado(navController)
        }
    }
    composable(Destinos.REPORTES) {
        if (PermisosRol.tieneSeccion(rol, SeccionMenu.REPORTES)) {
            ReportesScreen(alVolver = { navController.popBackStack() })
        } else {
            VolverSiNoAutorizado(navController)
        }
    }
}

/** Mapeo de secciones del menu a rutas implementadas. */
private val RUTAS_SECCIONES =
    mapOf(
        SeccionMenu.USUARIOS to Destinos.USUARIOS_ADMIN,
        SeccionMenu.TIENDAS to Destinos.TIENDAS,
        SeccionMenu.PRODUCTOS to Destinos.PRODUCTOS,
        SeccionMenu.VEHICULOS to Destinos.VEHICULOS,
        SeccionMenu.PEDIDOS to Destinos.PEDIDOS,
        SeccionMenu.CARGAS to Destinos.CARGAS,
        SeccionMenu.MIS_PEDIDOS to Destinos.MIS_PEDIDOS,
        SeccionMenu.MI_CARGA to Destinos.MI_CARGA,
        SeccionMenu.RUTAS to Destinos.RUTA_PREVIEW,
        SeccionMenu.SUPERVISION to Destinos.SUPERVISION,
        SeccionMenu.MI_RUTA to Destinos.RECORRIDO,
        SeccionMenu.PARADAS to Destinos.RECORRIDO,
        SeccionMenu.ENTREGAS to Destinos.ENTREGAS,
        SeccionMenu.INCIDENCIAS to Destinos.INCIDENCIAS,
        SeccionMenu.MIS_ENTREGAS to Destinos.MIS_ENTREGAS,
        SeccionMenu.NOTIFICACIONES to Destinos.NOTIFICACIONES,
        SeccionMenu.REPORTES to Destinos.REPORTES,
    )

/** Ruta de una seccion de la barra inferior; el inicio es la ruta HOME. */
private fun rutaBarra(seccion: SeccionMenu): String? = if (seccion == SeccionMenu.INICIO) Destinos.HOME else RUTAS_SECCIONES[seccion]

/** Defensa en profundidad: un rol sin permiso vuelve al inicio. */
@Composable
private fun VolverSiNoAutorizado(navController: NavController) {
    LaunchedEffect(Unit) { navController.popBackStack() }
}
