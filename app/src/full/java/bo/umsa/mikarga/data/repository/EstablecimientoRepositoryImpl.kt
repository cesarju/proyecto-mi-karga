package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.local.B2CacheStore
import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.data.remote.SupabaseErrores
import bo.umsa.mikarga.data.remote.dto.ActivoDto
import bo.umsa.mikarga.data.remote.dto.EstablecimientoDto
import bo.umsa.mikarga.data.remote.dto.EstablecimientoEscrituraDto
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.Establecimiento
import bo.umsa.mikarga.domain.repository.EstablecimientoRepository
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Establecimientos contra PostgREST, con caché Room para el flavor full. */
@Singleton
class EstablecimientoRepositoryImpl
    @Inject
    constructor(
        private val api: MiKargaApi,
        private val cache: B2CacheStore,
        private val json: Json,
    ) : EstablecimientoRepository {
        override suspend fun listar(): List<Establecimiento> =
            try {
                val remotos =
                    try {
                        api.listarEstablecimientos()
                    } catch (e: IOException) {
                        return desdeCache(e)
                    } catch (e: SerializationException) {
                        return desdeCache(e)
                    }
                cache.guardarCatalogo(B2CacheStore.TIPO_ESTABLECIMIENTOS, EstablecimientoDto.serializer(), remotos)
                remotos.map { it.aDominio() }
            } catch (e: HttpException) {
                throw SupabaseErrores.mapear(e, json)
            }

        override suspend fun crear(establecimiento: Establecimiento): Establecimiento =
            ejecutar {
                val guardado =
                    api
                        .crearEstablecimiento(establecimiento.aEscritura())
                        .firstOrNull()
                        ?: throw ErrorDominio(CodigoError.SERVIDOR, "El servidor no devolvio el establecimiento creado.")
                reflejarEnCache(guardado)
                guardado.aDominio()
            }

        override suspend fun actualizar(establecimiento: Establecimiento): Establecimiento =
            ejecutar {
                val guardado =
                    api
                        .actualizarEstablecimiento(establecimiento.id.comoFiltro(), establecimiento.aEscritura())
                        .firstOrNull()
                        ?: throw ErrorDominio(CodigoError.SERVIDOR, "El servidor no devolvio el establecimiento actualizado.")
                reflejarEnCache(guardado)
                guardado.aDominio()
            }

        override suspend fun cambiarActivo(
            id: String,
            activo: Boolean,
        ): Establecimiento =
            ejecutar {
                val guardado =
                    api
                        .activarEstablecimiento(id.comoFiltro(), ActivoDto(activo))
                        .firstOrNull()
                        ?: throw ErrorDominio(CodigoError.SERVIDOR, "El servidor no devolvio el establecimiento actualizado.")
                reflejarEnCache(guardado)
                guardado.aDominio()
            }

        private suspend fun desdeCache(e: Exception): List<Establecimiento> {
            val tipo = B2CacheStore.TIPO_ESTABLECIMIENTOS
            val guardados = cache.leerCatalogo(tipo, EstablecimientoDto.serializer())
            if (guardados.isNullOrEmpty()) {
                throw if (e is IOException) SupabaseErrores.sinConexion(e) else SupabaseErrores.respuestaInvalida(e)
            }
            return guardados.map { it.aDominio() }
        }

        private suspend fun reflejarEnCache(guardado: EstablecimientoDto) {
            val tipo = B2CacheStore.TIPO_ESTABLECIMIENTOS
            val actuales = cache.leerCatalogo(tipo, EstablecimientoDto.serializer()).orEmpty().toMutableList()
            val indice = actuales.indexOfFirst { (it.externalId ?: it.id) == (guardado.externalId ?: guardado.id) }
            if (indice >= 0) {
                actuales[indice] = guardado
            } else {
                actuales.add(0, guardado)
            }
            cache.guardarCatalogo(tipo, EstablecimientoDto.serializer(), actuales)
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

        private fun Establecimiento.aEscritura(): EstablecimientoEscrituraDto =
            EstablecimientoEscrituraDto(
                externalId = id,
                nombre = nombre,
                tipo = tipo.codigo(),
                direccion = direccion,
                latitud = latitud,
                longitud = longitud,
                activo = activo,
            )
    }
