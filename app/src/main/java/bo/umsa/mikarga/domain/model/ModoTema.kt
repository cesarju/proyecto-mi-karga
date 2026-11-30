package bo.umsa.mikarga.domain.model

/** Preferencia de tema de la app. */
enum class ModoTema {
    SISTEMA,
    CLARO,
    OSCURO,
    ;

    /** Indica si debe usarse el esquema oscuro dado el modo del sistema. */
    fun esOscuro(sistemaOscuro: Boolean): Boolean =
        when (this) {
            SISTEMA -> sistemaOscuro
            CLARO -> false
            OSCURO -> true
        }

    /** Modo resultante de pulsar el interruptor claro/oscuro. */
    fun alternar(sistemaOscuro: Boolean): ModoTema = if (esOscuro(sistemaOscuro)) CLARO else OSCURO

    companion object {
        fun desdeNombre(nombre: String?): ModoTema = entries.firstOrNull { it.name == nombre } ?: SISTEMA
    }
}
