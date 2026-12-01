package bo.umsa.mikarga.domain.model

/** Secciones de la aplicacion (barra inferior y menu "Mas"). */
enum class SeccionMenu(
    val titulo: String,
) {
    INICIO("Inicio"),
    USUARIOS("Usuarios"),
    TIENDAS("Tiendas"),
    PRODUCTOS("Productos"),
    VEHICULOS("Vehiculos"),
    PEDIDOS("Pedidos"),
    CARGAS("Cargas"),
    RUTAS("Rutas"),
    SUPERVISION("Supervisión"),
    POSICIONES("Posiciones"),
    ENTREGAS("Entregas"),
    INCIDENCIAS("Incidencias"),
    MI_CARGA("Mi carga"),
    MI_RUTA("Mi ruta"),
    PARADAS("Paradas"),
    MIS_PEDIDOS("Mis pedidos"),
    MIS_ENTREGAS("Mis entregas"),
    NOTIFICACIONES("Notificaciones"),
    REPORTES("Reportes"),
}

/**
 * Matriz de acceso a secciones por rol. La UI solo muestra estas secciones;
 * el backend aplica la misma matriz con RLS.
 */
object PermisosRol {
    fun secciones(rol: Rol): List<SeccionMenu> =
        when (rol) {
            Rol.ADMIN ->
                listOf(
                    SeccionMenu.INICIO,
                    SeccionMenu.USUARIOS,
                    SeccionMenu.TIENDAS,
                    SeccionMenu.PRODUCTOS,
                    SeccionMenu.VEHICULOS,
                    SeccionMenu.PEDIDOS,
                    SeccionMenu.CARGAS,
                    SeccionMenu.RUTAS,
                    SeccionMenu.SUPERVISION,
                    SeccionMenu.POSICIONES,
                    SeccionMenu.ENTREGAS,
                    SeccionMenu.INCIDENCIAS,
                    SeccionMenu.NOTIFICACIONES,
                    SeccionMenu.REPORTES,
                )

            Rol.LOGISTICS ->
                listOf(
                    SeccionMenu.INICIO,
                    SeccionMenu.PEDIDOS,
                    SeccionMenu.CARGAS,
                    SeccionMenu.RUTAS,
                    SeccionMenu.SUPERVISION,
                    SeccionMenu.VEHICULOS,
                    SeccionMenu.TIENDAS,
                    SeccionMenu.PRODUCTOS,
                    SeccionMenu.POSICIONES,
                    SeccionMenu.ENTREGAS,
                    SeccionMenu.INCIDENCIAS,
                    SeccionMenu.NOTIFICACIONES,
                    SeccionMenu.REPORTES,
                )

            Rol.DRIVER ->
                listOf(
                    SeccionMenu.INICIO,
                    SeccionMenu.MI_CARGA,
                    SeccionMenu.MI_RUTA,
                    SeccionMenu.PARADAS,
                    SeccionMenu.MIS_PEDIDOS,
                    SeccionMenu.ENTREGAS,
                    SeccionMenu.INCIDENCIAS,
                    SeccionMenu.MIS_ENTREGAS,
                    SeccionMenu.NOTIFICACIONES,
                )

            Rol.STORE ->
                listOf(
                    SeccionMenu.INICIO,
                    SeccionMenu.MIS_PEDIDOS,
                    SeccionMenu.MIS_ENTREGAS,
                    SeccionMenu.NOTIFICACIONES,
                )
        }

    /** Destinos fijos de la barra inferior (sin contar "Mas"), en orden de aparicion. */
    fun seccionesInferiores(rol: Rol): List<SeccionMenu> =
        when (rol) {
            Rol.ADMIN, Rol.LOGISTICS ->
                listOf(
                    SeccionMenu.INICIO,
                    SeccionMenu.PEDIDOS,
                    SeccionMenu.CARGAS,
                    SeccionMenu.SUPERVISION,
                )

            Rol.DRIVER ->
                listOf(
                    SeccionMenu.INICIO,
                    SeccionMenu.MI_CARGA,
                    SeccionMenu.MI_RUTA,
                    SeccionMenu.INCIDENCIAS,
                )

            Rol.STORE ->
                listOf(
                    SeccionMenu.INICIO,
                    SeccionMenu.MIS_PEDIDOS,
                    SeccionMenu.MIS_ENTREGAS,
                    SeccionMenu.NOTIFICACIONES,
                )
        }

    /** Secciones permitidas que no caben en la barra inferior y viven en "Mas". */
    fun seccionesMas(rol: Rol): List<SeccionMenu> = secciones(rol) - seccionesInferiores(rol).toSet()

    /** El unico rol que puede abrir la gestion de usuarios. */
    fun puedeGestionarUsuarios(rol: Rol): Boolean = rol == Rol.ADMIN

    /** Defensa en profundidad: la seccion debe estar en la matriz del rol. */
    fun tieneSeccion(
        rol: Rol,
        seccion: SeccionMenu,
    ): Boolean = seccion in secciones(rol)

    /**
     * Permisos de escritura de la fase A1. Admin gestiona todo el catalogo;
     * logistica gestiona establecimientos, vehiculos, pedidos y cargas;
     * el conductor solo consulta y la tienda solo crea sus pedidos.
     */
    fun puedeGestionar(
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
                    )

            Rol.LOGISTICS ->
                seccion in
                    setOf(
                        SeccionMenu.TIENDAS,
                        SeccionMenu.VEHICULOS,
                        SeccionMenu.PEDIDOS,
                        SeccionMenu.CARGAS,
                    )

            Rol.DRIVER, Rol.STORE -> false
        }
}
