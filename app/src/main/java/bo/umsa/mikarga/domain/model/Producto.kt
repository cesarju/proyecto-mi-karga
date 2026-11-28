package bo.umsa.mikarga.domain.model

/** Categorias del catalogo de lacteos. */
enum class CategoriaProducto(
    val etiqueta: String,
) {
    LECHE("Leche"),
    YOGUR("Yogur"),
    QUESO("Queso"),
    MANTEQUILLA("Mantequilla"),
    CREMA("Crema"),
    OTRO("Otro"),
}

/** Producto del catalogo. `pesoKg` corresponde a una unidad de venta. */
data class Producto(
    val id: String,
    val nombre: String,
    val categoria: CategoriaProducto,
    val unidad: String,
    val pesoKg: Double,
    val precioBs: Double = 0.0,
    val activo: Boolean = true,
)
