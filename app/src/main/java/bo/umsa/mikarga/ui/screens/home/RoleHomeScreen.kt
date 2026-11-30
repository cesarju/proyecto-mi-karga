package bo.umsa.mikarga.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PinDrop
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import bo.umsa.mikarga.R
import bo.umsa.mikarga.domain.model.PermisosRol
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.SeccionMenu
import bo.umsa.mikarga.domain.model.Sesion
import bo.umsa.mikarga.domain.model.Usuario
import bo.umsa.mikarga.ui.common.descripcionPanel
import bo.umsa.mikarga.ui.common.etiqueta
import bo.umsa.mikarga.ui.common.tituloPanel
import bo.umsa.mikarga.ui.screens.common.SectionPlaceholder
import bo.umsa.mikarga.ui.theme.MiKargaTheme
import kotlinx.coroutines.launch

/**
 * Inicio por rol: menu lateral con las secciones permitidas y contenido de la
 * seccion seleccionada. Las secciones implementadas se abren como pantallas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleHomeScreen(
    sesion: Sesion,
    alCerrarSesion: () -> Unit,
    alAbrirSeccion: (SeccionMenu) -> Unit,
    modoOscuro: Boolean = false,
    alAlternarTema: () -> Unit = {},
) {
    val secciones = remember(sesion.usuario.rol) { PermisosRol.secciones(sesion.usuario.rol) }
    var seleccionNombre by rememberSaveable { mutableStateOf(SeccionMenu.INICIO.name) }
    val seleccion = SeccionMenu.valueOf(seleccionNombre)
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                DrawerHeader(sesion.usuario)
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                secciones.forEach { seccion ->
                    NavigationDrawerItem(
                        label = { Text(seccion.titulo) },
                        icon = { Icon(iconoSeccion(seccion), contentDescription = null) },
                        selected = seleccion == seccion,
                        onClick = {
                            scope.launch { drawerState.close() }
                            if (esSeccionNavegable(sesion.usuario.rol, seccion)) {
                                alAbrirSeccion(seccion)
                            } else {
                                seleccionNombre = seccion.name
                            }
                        },
                        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider()
                NavigationDrawerItem(
                    label = { Text("Cerrar sesion") },
                    icon = { Icon(Icons.Outlined.Logout, contentDescription = null) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        alCerrarSesion()
                    },
                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
                )
            }
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(seleccion.titulo, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = sesion.usuario.nombre,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Outlined.Menu, contentDescription = "Abrir menu")
                        }
                    },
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
                        IconButton(onClick = alCerrarSesion) {
                            Icon(Icons.Outlined.Logout, contentDescription = "Cerrar sesion")
                        }
                    },
                )
            },
        ) { padding ->
            if (seleccion == SeccionMenu.INICIO) {
                InicioPanel(sesion, Modifier.padding(padding))
            } else {
                SectionPlaceholder(titulo = seleccion.titulo, modifier = Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun DrawerHeader(usuario: Usuario) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp)) {
        Text(
            text = usuario.nombre,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = usuario.email,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(50),
            modifier = Modifier.padding(top = 10.dp),
        ) {
            Text(
                text = usuario.rol.etiqueta(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun InicioPanel(
    sesion: Sesion,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Hola, ${sesion.usuario.nombre}",
            style = MaterialTheme.typography.headlineSmall,
        )
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(
                text = "Rol: ",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = sesion.usuario.rol.etiqueta(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = sesion.usuario.rol.tituloPanel(),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = sesion.usuario.rol.descripcionPanel(),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        Text(
            text = "Selecciona una seccion del menu. Solo veras las opciones permitidas para tu rol.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Secciones que ya tienen pantalla propia en A1 y A2. */
private fun esSeccionNavegable(
    rol: Rol,
    seccion: SeccionMenu,
): Boolean =
    when (rol) {
        Rol.ADMIN ->
            seccion in
                setOf(
                    SeccionMenu.USUARIOS,
                    SeccionMenu.TIENDAS,
                    SeccionMenu.PRODUCTOS,
                    SeccionMenu.VEHICULOS,
                    SeccionMenu.PEDIDOS,
                    SeccionMenu.CARGAS,
                    SeccionMenu.RUTAS,
                    SeccionMenu.SUPERVISION,
                    SeccionMenu.ENTREGAS,
                    SeccionMenu.INCIDENCIAS,
                    SeccionMenu.NOTIFICACIONES,
                    SeccionMenu.REPORTES,
                )

        Rol.LOGISTICS ->
            seccion in
                setOf(
                    SeccionMenu.TIENDAS,
                    SeccionMenu.PRODUCTOS,
                    SeccionMenu.VEHICULOS,
                    SeccionMenu.PEDIDOS,
                    SeccionMenu.CARGAS,
                    SeccionMenu.RUTAS,
                    SeccionMenu.SUPERVISION,
                    SeccionMenu.ENTREGAS,
                    SeccionMenu.INCIDENCIAS,
                    SeccionMenu.NOTIFICACIONES,
                    SeccionMenu.REPORTES,
                )

        Rol.DRIVER ->
            seccion in
                setOf(
                    SeccionMenu.MI_CARGA,
                    SeccionMenu.MI_RUTA,
                    SeccionMenu.PARADAS,
                    SeccionMenu.MIS_ENTREGAS,
                    SeccionMenu.NOTIFICACIONES,
                )

        Rol.STORE ->
            seccion in
                setOf(
                    SeccionMenu.MIS_PEDIDOS,
                    SeccionMenu.MIS_ENTREGAS,
                    SeccionMenu.NOTIFICACIONES,
                )
    }

private val ICONOS_SECCIONES =
    mapOf(
        SeccionMenu.INICIO to Icons.Outlined.Home,
        SeccionMenu.USUARIOS to Icons.Outlined.Group,
        SeccionMenu.TIENDAS to Icons.Outlined.Storefront,
        SeccionMenu.PRODUCTOS to Icons.Outlined.Inventory2,
        SeccionMenu.VEHICULOS to Icons.Outlined.LocalShipping,
        SeccionMenu.PEDIDOS to Icons.Outlined.ReceiptLong,
        SeccionMenu.MIS_PEDIDOS to Icons.Outlined.ReceiptLong,
        SeccionMenu.CARGAS to Icons.Outlined.Work,
        SeccionMenu.MI_CARGA to Icons.Outlined.Work,
        SeccionMenu.RUTAS to Icons.Outlined.Route,
        SeccionMenu.SUPERVISION to Icons.Outlined.Route,
        SeccionMenu.MI_RUTA to Icons.Outlined.Route,
        SeccionMenu.POSICIONES to Icons.Outlined.Place,
        SeccionMenu.PARADAS to Icons.Outlined.PinDrop,
        SeccionMenu.ENTREGAS to Icons.Outlined.AssignmentTurnedIn,
        SeccionMenu.MIS_ENTREGAS to Icons.Outlined.AssignmentTurnedIn,
        SeccionMenu.INCIDENCIAS to Icons.Outlined.Warning,
        SeccionMenu.NOTIFICACIONES to Icons.Outlined.Notifications,
        SeccionMenu.REPORTES to Icons.Outlined.BarChart,
    )

private fun iconoSeccion(seccion: SeccionMenu): ImageVector = ICONOS_SECCIONES[seccion] ?: Icons.Outlined.Home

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
            alCerrarSesion = {},
            alAbrirSeccion = {},
        )
    }
}
