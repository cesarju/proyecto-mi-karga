package bo.umsa.mikarga.domain.repository

import bo.umsa.mikarga.domain.model.Producto

/** Catalogo de productos. Admin gestiona; logistica solo consulta. */
interface ProductoRepository {
    suspend fun listar(): List<Producto>

    suspend fun crear(producto: Producto): Producto

    suspend fun actualizar(producto: Producto): Producto

    suspend fun cambiarActivo(
        id: String,
        activo: Boolean,
    ): Producto
}
