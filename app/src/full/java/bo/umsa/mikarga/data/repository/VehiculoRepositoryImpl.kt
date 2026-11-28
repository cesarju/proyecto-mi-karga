package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.auth.SessionStore
import bo.umsa.mikarga.data.local.B2CacheStore
import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.data.remote.SupabaseErrores
import bo.umsa.mikarga.data.remote.dto.VehiculoDto
import bo.umsa.mikarga.data.remote.dto.VehiculoEscrituraDto
import bo.umsa.mikarga.data.remote.dto.VehiculoEstadoRpc
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoVehiculo
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Vehiculo
import bo.umsa.mikarga.domain.repository.VehiculoRepository
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Flota contra PostgREST/RPC, con caché Room para el flavor full. */
@Singleton
class VehiculoRepositoryImpl
    @Inject
    constructor(
        private val api: MiKargaApi,
        private val cache: B2CacheStore,
        private val sesion: SessionStore,
        private val json: Json,
    ) : VehiculoRepository {
        override suspend fun listar(): List<Vehiculo> =
            try {
                val remotos =
                    try {
                        api.listarVehiculos()
                    } catch (e: IOException) {
                        return desdeCache(e)
                    } catch (e: SerializationException) {
                        return desdeCache(e)
                    }
                cache.guardarCatalogo(B2CacheStore.TIPO_VEHICULOS, VehiculoDto.serializer(), remotos)
                remotos.map { it.aDominio() }
            } catch (e: HttpException) {
                throw SupabaseErrores.mapear(e, json)
            }

        override suspend fun crear(vehiculo: Vehiculo): Vehiculo =
            ejecutar {
                val guardado =
                    api
                        .crearVehiculo(vehiculo.aEscritura())
                        .firstOrNull()
                        ?: throw ErrorDominio(CodigoError.SERVIDOR, "El servidor no devolvio el vehiculo creado.")
                reflejarEnCache(guardado)
                guardado.aDominio()
            }

        override suspend fun actualizar(vehiculo: Vehiculo): Vehiculo =
            ejecutar {
                // Administracion edita ademas placa/modelo/capacidad; logistica
                // solo confirma el estado ya aplicado por la asignacion.
                val editado =
                    if (sesion.leer()?.usuario?.rol == Rol.ADMIN) {
                        api.actualizarVehiculo(vehiculo.id.comoFiltro(), vehiculo.aEscritura()).firstOrNull()
                    } else {
                        null
                    }
                val estado =
                    api.cambiarEstadoVehiculo(
                        VehiculoEstadoRpc(vehiculo.id, vehiculo.estado.codigo()),
                    )
                val final = if (editado == null) estado else editado.copy(estado = estado.estado)
                reflejarEnCache(final)
                final.aDominio()
            }

        override suspend fun cambiarEstado(
            id: String,
            estado: EstadoVehiculo,
        ): Vehiculo =
            ejecutar {
                val guardado = api.cambiarEstadoVehiculo(VehiculoEstadoRpc(id, estado.codigo()))
                reflejarEnCache(guardado)
                guardado.aDominio()
            }

        private suspend fun desdeCache(e: Exception): List<Vehiculo> {
            val guardados = cache.leerCatalogo(B2CacheStore.TIPO_VEHICULOS, VehiculoDto.serializer())
            if (guardados.isNullOrEmpty()) {
                throw if (e is IOException) SupabaseErrores.sinConexion(e) else SupabaseErrores.respuestaInvalida(e)
            }
            return guardados.map { it.aDominio() }
        }

        private suspend fun reflejarEnCache(guardado: VehiculoDto) {
            val tipo = B2CacheStore.TIPO_VEHICULOS
            val actuales = cache.leerCatalogo(tipo, VehiculoDto.serializer()).orEmpty().toMutableList()
            val indice = actuales.indexOfFirst { (it.externalId ?: it.id) == (guardado.externalId ?: guardado.id) }
            if (indice >= 0) {
                actuales[indice] = guardado
            } else {
                actuales.add(0, guardado)
            }
            cache.guardarCatalogo(tipo, VehiculoDto.serializer(), actuales)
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

        private fun Vehiculo.aEscritura(): VehiculoEscrituraDto =
            VehiculoEscrituraDto(
                externalId = id,
                placa = placa,
                modelo = modelo,
                capacidadKg = capacidadKg,
            )
    }
