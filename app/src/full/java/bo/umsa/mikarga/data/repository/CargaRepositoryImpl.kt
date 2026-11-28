package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.local.B2CacheStore
import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.data.remote.SupabaseErrores
import bo.umsa.mikarga.data.remote.dto.CargaAsignarRpc
import bo.umsa.mikarga.data.remote.dto.CargaDto
import bo.umsa.mikarga.data.remote.dto.CargaEstadoRpc
import bo.umsa.mikarga.domain.model.Carga
import bo.umsa.mikarga.domain.repository.CargaRepository
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Cargas contra Supabase: asignacion y estados por RPC, caché para el conductor. */
@Singleton
class CargaRepositoryImpl
    @Inject
    constructor(
        private val api: MiKargaApi,
        private val cache: B2CacheStore,
        private val json: Json,
    ) : CargaRepository {
        override suspend fun listar(): List<Carga> =
            try {
                val remotos =
                    try {
                        api.listarCargas()
                    } catch (e: IOException) {
                        return desdeCache(e)
                    } catch (e: SerializationException) {
                        return desdeCache(e)
                    }
                cache.guardarItems(B2CacheStore.TIPO_CARGAS, CargaDto.serializer(), remotos) {
                    it.externalId ?: it.id
                }
                remotos.map { it.aDominio() }
            } catch (e: HttpException) {
                throw SupabaseErrores.mapear(e, json)
            }

        override suspend fun obtener(id: String): Carga? =
            try {
                val remota =
                    try {
                        api.obtenerCarga(filtro = id.comoFiltro()).firstOrNull()
                    } catch (_: IOException) {
                        cache.leerItem(B2CacheStore.TIPO_CARGAS, id, CargaDto.serializer())
                    } catch (e: SerializationException) {
                        val guardada =
                            cache.leerItem(B2CacheStore.TIPO_CARGAS, id, CargaDto.serializer())
                                ?: throw SupabaseErrores.respuestaInvalida(e)
                        guardada
                    }
                remota?.let { dto ->
                    cache.guardarItem(B2CacheStore.TIPO_CARGAS, id, CargaDto.serializer(), dto)
                    dto.aDominio()
                }
            } catch (e: HttpException) {
                throw SupabaseErrores.mapear(e, json)
            }

        override suspend fun crear(carga: Carga): Carga =
            ejecutar {
                val asignada =
                    api.asignarCarga(
                        CargaAsignarRpc(
                            pOrderIds = carga.pedidoIds,
                            pVehicleId = carga.vehiculoId.orEmpty(),
                            pDriverId = carga.conductorId.orEmpty(),
                            pExternalId = carga.id,
                        ),
                    )
                hidratar(asignada)
            }

        override suspend fun actualizar(carga: Carga): Carga =
            ejecutar {
                val cambiada =
                    api.cambiarEstadoCarga(
                        CargaEstadoRpc(pLoadId = carga.id, pStatus = carga.estado.codigo()),
                    )
                hidratar(cambiada)
            }

        private suspend fun desdeCache(e: Exception): List<Carga> {
            val guardadas = cache.leerItems(B2CacheStore.TIPO_CARGAS, CargaDto.serializer())
            if (guardadas.isNullOrEmpty()) {
                throw if (e is IOException) SupabaseErrores.sinConexion(e) else SupabaseErrores.respuestaInvalida(e)
            }
            return guardadas.map { it.aDominio() }
        }

        /** La RPC devuelve la fila sin relaciones: se completa con PostgREST. */
        private suspend fun hidratar(respuesta: CargaDto): Carga {
            val id = respuesta.externalId ?: respuesta.id
            val completa = api.obtenerCarga(filtro = id.comoFiltro()).firstOrNull() ?: respuesta
            cache.guardarItem(B2CacheStore.TIPO_CARGAS, id, CargaDto.serializer(), completa)
            return completa.aDominio()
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
    }
