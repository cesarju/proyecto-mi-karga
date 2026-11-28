package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.local.B2CacheStore
import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.data.remote.SupabaseErrores
import bo.umsa.mikarga.data.remote.dto.ActivoDto
import bo.umsa.mikarga.data.remote.dto.ProductoDto
import bo.umsa.mikarga.data.remote.dto.ProductoEscrituraDto
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Producto
import bo.umsa.mikarga.domain.repository.ProductoRepository
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Catalogo de productos contra PostgREST, con caché Room para el flavor full. */
@Singleton
class ProductoRepositoryImpl
    @Inject
    constructor(
        private val api: MiKargaApi,
        private val cache: B2CacheStore,
        private val json: Json,
    ) : ProductoRepository {
        override suspend fun listar(): List<Producto> =
            try {
                val remotos =
                    try {
                        api.listarProductos()
                    } catch (e: IOException) {
                        return desdeCache(e)
                    } catch (e: SerializationException) {
                        return desdeCache(e)
                    }
                cache.guardarCatalogo(B2CacheStore.TIPO_PRODUCTOS, ProductoDto.serializer(), remotos)
                remotos.map { it.aDominio() }
            } catch (e: HttpException) {
                throw SupabaseErrores.mapear(e, json)
            }

        override suspend fun crear(producto: Producto): Producto =
            ejecutar {
                val guardado =
                    api
                        .crearProducto(producto.aEscritura())
                        .firstOrNull()
                        ?: throw ErrorDominio(CodigoError.SERVIDOR, "El servidor no devolvio el producto creado.")
                reflejarEnCache(guardado)
                guardado.aDominio()
            }

        override suspend fun actualizar(producto: Producto): Producto =
            ejecutar {
                val guardado =
                    api
                        .actualizarProducto(producto.id.comoFiltro(), producto.aEscritura())
                        .firstOrNull()
                        ?: throw ErrorDominio(CodigoError.SERVIDOR, "El servidor no devolvio el producto actualizado.")
                reflejarEnCache(guardado)
                guardado.aDominio()
            }

        override suspend fun cambiarActivo(
            id: String,
            activo: Boolean,
        ): Producto =
            ejecutar {
                val guardado =
                    api
                        .activarProducto(id.comoFiltro(), ActivoDto(activo))
                        .firstOrNull()
                        ?: throw ErrorDominio(CodigoError.SERVIDOR, "El servidor no devolvio el producto actualizado.")
                reflejarEnCache(guardado)
                guardado.aDominio()
            }

        private suspend fun desdeCache(e: Exception): List<Producto> {
            val guardados = cache.leerCatalogo(B2CacheStore.TIPO_PRODUCTOS, ProductoDto.serializer())
            if (guardados.isNullOrEmpty()) {
                throw if (e is IOException) SupabaseErrores.sinConexion(e) else SupabaseErrores.respuestaInvalida(e)
            }
            return guardados.map { it.aDominio() }
        }

        private suspend fun reflejarEnCache(guardado: ProductoDto) {
            val actuales = cache.leerCatalogo(B2CacheStore.TIPO_PRODUCTOS, ProductoDto.serializer()).orEmpty().toMutableList()
            val indice = actuales.indexOfFirst { (it.externalId ?: it.id) == (guardado.externalId ?: guardado.id) }
            if (indice >= 0) {
                actuales[indice] = guardado
            } else {
                actuales.add(0, guardado)
            }
            cache.guardarCatalogo(B2CacheStore.TIPO_PRODUCTOS, ProductoDto.serializer(), actuales)
        }

        private suspend fun <T> ejecutar(bloque: suspend () -> T): T =
            try {
                bloque()
            } catch (e: HttpException) {
                throw SupabaseErrores.mapear(e, json)
            } catch (e: IOException) {
                throw SupabaseErrores.sinConexion(e)
            } catch (e: SerializationException) {
                throw SupabaseErrores.respuestaInvalida(e)
            }

        private fun Producto.aEscritura(): ProductoEscrituraDto =
            ProductoEscrituraDto(
                externalId = id,
                nombre = nombre,
                categoria = categoria.codigo(),
                unidad = unidad,
                pesoKg = pesoKg,
                precioBs = precioBs,
                activo = activo,
            )
    }
