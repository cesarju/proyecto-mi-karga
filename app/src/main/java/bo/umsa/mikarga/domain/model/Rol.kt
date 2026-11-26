package bo.umsa.mikarga.domain.model

/**
 * Roles del sistema MiKarga. La interfaz y los permisos dependen del rol.
 */
enum class Rol(
    val codigo: String,
) {
    ADMIN("admin"),
    LOGISTICS("logistics"),
    DRIVER("driver"),
    STORE("store"),
    ;

    companion object {
        /** Devuelve el rol asociado al codigo, o null si no existe. */
        fun desdeCodigo(codigo: String): Rol? = entries.firstOrNull { it.codigo == codigo }
    }
}
