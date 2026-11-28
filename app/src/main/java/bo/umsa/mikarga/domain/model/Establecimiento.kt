package bo.umsa.mikarga.domain.model

/** Tipos de puntos de entrega del caso de estudio. */
enum class TipoEstablecimiento(
    val etiqueta: String,
) {
    TIENDA("Tienda"),
    SUPERMERCADO("Supermercado"),
    DISTRIBUIDORA("Distribuidora"),
}

/** Establecimiento con direccion y coordenadas para la futura ruta. */
data class Establecimiento(
    val id: String,
    val nombre: String,
    val tipo: TipoEstablecimiento,
    val direccion: String,
    val latitud: Double,
    val longitud: Double,
    val activo: Boolean = true,
)
