package bo.umsa.mikarga.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PinDrop
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.Work
import androidx.compose.ui.graphics.vector.ImageVector
import bo.umsa.mikarga.domain.model.SeccionMenu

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

/** Icono de la seccion en la barra inferior y en el menu "Mas". */
fun SeccionMenu.icono(): ImageVector = ICONOS_SECCIONES[this] ?: Icons.Outlined.Home
