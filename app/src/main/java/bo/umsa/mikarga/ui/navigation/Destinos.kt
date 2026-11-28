package bo.umsa.mikarga.ui.navigation

/** Rutas de navegacion de la aplicacion. */
object Destinos {
    const val LOGIN = "login"
    const val RECUPERAR = "recuperar"
    const val HOME = "home"
    const val USUARIOS_ADMIN = "usuarios_admin"
    const val TIENDAS = "tiendas"
    const val PRODUCTOS = "productos"
    const val VEHICULOS = "vehiculos"
    const val PEDIDOS = "pedidos"
    const val CARGAS = "cargas"
    const val MIS_PEDIDOS = "mis_pedidos"
    const val MI_CARGA = "mi_carga"
    const val RUTA_PREVIEW = "ruta_preview"
    const val RECORRIDO = "recorrido"
    const val SUPERVISION = "supervision"
    const val ENTREGAS = "entregas"
    const val INCIDENCIAS = "incidencias"
    const val MIS_ENTREGAS = "mis_entregas"
    const val NOTIFICACIONES = "notificaciones"
    const val REPORTES = "reportes"
    const val ENTREGA = "entrega/{rutaId}/{paradaId}"

    fun entrega(
        rutaId: String,
        paradaId: String,
    ): String = "entrega/$rutaId/$paradaId"

    /** Deep link usado por las notificaciones locales y futuras push. */
    fun notificacion(
        pantalla: String,
        entidadId: String,
    ): String = "mikarga://notificacion/$pantalla/$entidadId"
}
