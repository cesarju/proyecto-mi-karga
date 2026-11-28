package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Producto
import bo.umsa.mikarga.domain.repository.ProductoRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Catalogo en memoria del flavor demo. */
@Singleton
class FakeProductoRepository
    @Inject
    constructor() : ProductoRepository {
        private val productos = DemoDatos.productos.toMutableList()
        private val bloqueo = Mutex()

        override suspend fun listar(): List<Producto> = bloqueo.withLock { productos.toList() }

        override suspend fun crear(producto: Producto): Producto =
            bloqueo.withLock {
                val nuevo = producto.copy(id = producto.id.ifBlank { UUID.randomUUID().toString() })
                productos.add(0, nuevo)
                nuevo
            }

        override suspend fun actualizar(producto: Producto): Producto =
            bloqueo.withLock {
                productos[indiceDe(producto.id)] = producto
                producto
            }

        override suspend fun cambiarActivo(
            id: String,
            activo: Boolean,
        ): Producto =
            bloqueo.withLock {
                val indice = indiceDe(id)
                val actualizado = productos[indice].copy(activo = activo)
                productos[indice] = actualizado
                actualizado
            }

        private fun indiceDe(id: String): Int =
            productos.indexOfFirst { it.id == id }.takeIf { it >= 0 }
                ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro el producto.")
    }
