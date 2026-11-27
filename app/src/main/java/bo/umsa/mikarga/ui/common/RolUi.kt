package bo.umsa.mikarga.ui.common

import bo.umsa.mikarga.domain.model.Rol

/** Nombre visible del rol. */
fun Rol.etiqueta(): String =
    when (this) {
        Rol.ADMIN -> "Administrador"
        Rol.LOGISTICS -> "Logistica"
        Rol.DRIVER -> "Conductor"
        Rol.STORE -> "Tienda"
    }

/** Descripcion del panel de inicio segun el rol. */
fun Rol.descripcionPanel(): String =
    when (this) {
        Rol.ADMIN -> "Gestiona usuarios, catalogo y toda la operacion logistica."
        Rol.LOGISTICS -> "Aprueba pedidos, asigna cargas y supervisa las rutas."
        Rol.DRIVER -> "Consulta tu carga, tu ruta y registra entregas e incidencias."
        Rol.STORE -> "Revisa tus pedidos y confirma la recepcion de la mercaderia."
    }

/** Titulo del panel de inicio segun el rol. */
fun Rol.tituloPanel(): String =
    when (this) {
        Rol.ADMIN -> "Panel de administracion"
        Rol.LOGISTICS -> "Panel de logistica"
        Rol.DRIVER -> "Mi jornada"
        Rol.STORE -> "Mi tienda"
    }
