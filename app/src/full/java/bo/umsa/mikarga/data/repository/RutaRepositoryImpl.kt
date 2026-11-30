package bo.umsa.mikarga.data.repository

import bo.umsa.mikarga.data.auth.SessionStore
import bo.umsa.mikarga.data.local.B2CacheStore
import bo.umsa.mikarga.data.remote.MiKargaApi
import bo.umsa.mikarga.data.remote.SupabaseErrores
import bo.umsa.mikarga.data.remote.dto.ParadaActualizacionDto
import bo.umsa.mikarga.data.remote.dto.ParadaEscrituraDto
import bo.umsa.mikarga.data.remote.dto.ParadaFilaDto
import bo.umsa.mikarga.data.remote.dto.RutaActualizacionDto
import bo.umsa.mikarga.data.remote.dto.RutaEscrituraDto
import bo.umsa.mikarga.data.remote.dto.RutaFilaDto
import bo.umsa.mikarga.domain.model.CodigoError
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.ErrorDominio
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.ParametrosRuta
import bo.umsa.mikarga.domain.model.Rol
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.reglas.GeometriaRutas
import bo.umsa.mikarga.domain.repository.RutaRepository
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rutas persistidas en Supabase con cache Room.
 *
 * Logistica crea y actualiza la ruta por PostgREST (RLS `routes_logistics_all`);
 * el conductor solo lee (`routes_driver_select`) y deja la escritura de
 * posiciones, entregas y recalculos a las Edge Functions de B3/B4.
 */
@Singleton
class RutaRepositoryImpl
    @Inject
    constructor(
        private val api: MiKargaApi,
        private val cache: B2CacheStore,
        private val sesion: SessionStore,
        private val json: Json,
    ) : RutaRepository {
        override suspend fun obtener(cargaId: String): Ruta? =
            try {
                val remota =
                    api
                        .listarRutas(externalId = cargaId.comoFiltro())
                        .firstOrNull()
                        ?.aDominio()
                        ?.let { conTrazado(it) }
                remota?.let { guardarCache(it) }
                remota ?: leerCache(cargaId)
            } catch (_: IOException) {
                leerCache(cargaId)
            } catch (_: SerializationException) {
                leerCache(cargaId)
            } catch (e: HttpException) {
                throw SupabaseErrores.mapear(e, json)
            }

        override suspend fun obtenerPorId(id: String): Ruta? =
            try {
                // Los IDs locales del motor (`rut-<uuid>`) no son UUID de la
                // base: para ellos se consulta por external_id y se evita un
                // HTTP 400 del filtro de columna UUID.
                val base =
                    if (esUuid(id)) {
                        api.listarRutas(id = id.comoFiltro()).firstOrNull()?.aDominio()
                    } else {
                        api.listarRutas(externalId = id.comoFiltro()).firstOrNull()?.aDominio()
                    }
                val remota = base?.let { conTrazado(it) }
                remota?.let { guardarCache(it) }
                remota ?: leerCache(id)
            } catch (_: IOException) {
                leerCache(id)
            } catch (_: SerializationException) {
                leerCache(id)
            } catch (e: HttpException) {
                throw SupabaseErrores.mapear(e, json)
            }

        override suspend fun guardar(ruta: Ruta): Ruta {
            guardarCache(ruta)
            val rol = sesion.leer()?.usuario?.rol
            if (rol != Rol.LOGISTICS && rol != Rol.ADMIN) {
                // El conductor no escribe routes/route_stops: lo hacen las Edge
                // Functions con service_role al sincronizar entregas y recalculos.
                return ruta
            }
            return try {
                val carga =
                    api.obtenerCarga(filtro = ruta.cargaId.comoFiltro()).firstOrNull()
                        ?: throw ErrorDominio(CodigoError.NO_ENCONTRADO, "No se encontro la carga de la ruta.")
                val existente = api.listarRutas(externalId = ruta.cargaId.comoFiltro()).firstOrNull()
                val baseEpoch = existente?.createdAt.aEpochSegundos() ?: Instant.now().epochSecond
                val routeId =
                    if (existente == null) {
                        api
                            .crearRuta(
                                RutaEscrituraDto(
                                    externalId = ruta.cargaId,
                                    loadId = carga.id,
                                    version = ruta.version,
                                    totalKm = ruta.distanciaTotalKm,
                                ),
                            ).firstOrNull()
                            ?.id
                            ?: throw ErrorDominio(CodigoError.SERVIDOR, "El servidor no devolvio la ruta creada.")
                    } else {
                        api
                            .actualizarRuta(
                                filtro = existente.id.comoFiltro(),
                                body =
                                    RutaActualizacionDto(
                                        version = ruta.version,
                                        totalKm = ruta.distanciaTotalKm,
                                    ),
                            ).firstOrNull()
                            ?.id ?: existente.id
                    }
                val tiendas = mutableMapOf<String, String>()
                api.listarTiendasIdentificadores().forEach { tienda ->
                    tiendas[tienda.id] = tienda.id
                    tienda.externalId?.let { tiendas[it] = tienda.id }
                }
                val guardadas =
                    api
                        .listarRutas(externalId = ruta.cargaId.comoFiltro())
                        .firstOrNull()
                        ?.paradas
                        .orEmpty()
                        .associateBy { it.storeId }
                val idsReales = mutableMapOf<String, String>()
                ruta.paradas.forEach { parada ->
                    val storeId =
                        tiendas[parada.establecimientoId]
                            ?: parada.establecimientoId.takeIf { esUuid(it) }
                            ?: throw ErrorDominio(
                                CodigoError.NO_ENCONTRADO,
                                "No se encontro el establecimiento ${parada.establecimientoId}.",
                            )
                    val eta = Instant.ofEpochSecond(baseEpoch + parada.etaMinutosAcumulado * 60L).toString()
                    val idReal = guardadas[storeId]
                    if (idReal == null) {
                        val creada =
                            api
                                .crearParada(
                                    ParadaEscrituraDto(
                                        routeId = routeId,
                                        storeId = storeId,
                                        seq = parada.orden,
                                        eta = eta,
                                        status = parada.estado.codigo(),
                                    ),
                                ).firstOrNull()
                        idsReales[parada.id] = creada?.id ?: storeId
                    } else {
                        api.actualizarParada(
                            filtro = idReal.id.comoFiltro(),
                            body =
                                ParadaActualizacionDto(
                                    seq = parada.orden,
                                    eta = eta,
                                    status = parada.estado.codigo(),
                                ),
                        )
                        idsReales[parada.id] = idReal.id
                    }
                }
                val persistida =
                    ruta.copy(
                        id = routeId,
                        paradas = ruta.paradas.map { it.copy(id = idsReales[it.id] ?: it.id) },
                    )
                guardarCache(persistida)
                persistida
            } catch (e: HttpException) {
                throw SupabaseErrores.mapear(e, json)
            } catch (e: IOException) {
                throw SupabaseErrores.sinConexion(e)
            } catch (e: SerializationException) {
                throw SupabaseErrores.respuestaInvalida(e)
            }
        }

        override suspend fun listarActivas(): List<Ruta> =
            try {
                api
                    .listarRutas()
                    .map { it.aDominio() }
                    .map { conTrazado(it) }
                    .filter { it.activa }
                    .sortedByDescending { it.actualizadaEnEpochSegundos }
            } catch (e: HttpException) {
                throw SupabaseErrores.mapear(e, json)
            } catch (e: IOException) {
                throw SupabaseErrores.sinConexion(e)
            } catch (e: SerializationException) {
                throw SupabaseErrores.respuestaInvalida(e)
            }

        override suspend fun listarPorConductor(conductorId: String): List<Ruta> =
            try {
                api
                    .listarRutas()
                    .map { it.aDominio() }
                    .map { conTrazado(it) }
                    .filter { it.conductorId == conductorId }
            } catch (e: HttpException) {
                throw SupabaseErrores.mapear(e, json)
            } catch (e: IOException) {
                throw SupabaseErrores.sinConexion(e)
            } catch (e: SerializationException) {
                throw SupabaseErrores.respuestaInvalida(e)
            }

        private suspend fun leerCache(id: String): Ruta? =
            cache.leerItem(B2CacheStore.TIPO_RUTAS, id, RutaCacheDto.serializer())?.aDominio()

        private suspend fun guardarCache(ruta: Ruta) {
            val dto = ruta.aCache()
            cache.guardarItem(B2CacheStore.TIPO_RUTAS, ruta.cargaId, RutaCacheDto.serializer(), dto)
            cache.guardarItem(B2CacheStore.TIPO_RUTAS, ruta.id, RutaCacheDto.serializer(), dto)
        }

        /**
         * Sustituye la linea recta por la geometria vial calculada en el backend.
         * Si la API no esta habilitada o falla, la ruta conserva su trazado base.
         */
        private suspend fun conTrazado(ruta: Ruta): Ruta {
            if (ruta.paradas.isEmpty()) return ruta
            val identificador = if (esUuid(ruta.id)) ruta.id else ruta.cargaId
            return try {
                val respuesta = api.trazadoRuta(identificador)
                if (!respuesta.disponible || respuesta.puntos.size < 2) return ruta
                ruta.copy(trazado = respuesta.puntos.map { Coordenada(it.lat, it.lng) })
            } catch (_: IOException) {
                ruta
            } catch (_: SerializationException) {
                ruta
            } catch (_: HttpException) {
                ruta
            }
        }

        private fun RutaFilaDto.aDominio(): Ruta {
            val planta = ParametrosRuta.PLANTA
            val creadoEn = createdAt.aEpochSegundos() ?: 0L
            var anterior = planta
            var acumuladoMetros = 0.0
            val paradas =
                paradas.sortedBy { it.seq }.map { fila ->
                    val coordenada = fila.coordenada(planta)
                    val metros = GeometriaRutas.distanciaMetros(anterior, coordenada)
                    acumuladoMetros += metros
                    anterior = coordenada
                    ParadaRuta(
                        id = fila.id,
                        establecimientoId = fila.tienda?.externalId ?: fila.storeId,
                        nombre = fila.tienda?.nombre?.ifBlank { fila.storeId } ?: fila.storeId,
                        direccion = fila.tienda?.direccion.orEmpty(),
                        coordenada = coordenada,
                        orden = fila.seq,
                        estado = fila.status.aEstadoParada(),
                        distanciaDesdeAnteriorKm = metros / 1_000.0,
                        distanciaAcumuladaKm = acumuladoMetros / 1_000.0,
                        etaMinutosAcumulado = fila.eta.minutosDesde(creadoEn),
                    )
                }
            return Ruta(
                id = id,
                cargaId = carga?.externalId ?: externalId ?: loadId.orEmpty(),
                conductorId = carga?.driverId.orEmpty(),
                planta = planta,
                paradas = paradas,
                distanciaTotalKm = totalKm,
                etaTotalMinutos = paradas.maxOfOrNull { it.etaMinutosAcumulado } ?: 0,
                trazado = listOf(planta) + paradas.map { it.coordenada },
                actualizadaEnEpochSegundos = creadoEn,
                version = version,
            )
        }

        private fun ParadaFilaDto.coordenada(planta: Coordenada): Coordenada =
            Coordenada(
                latitud = tienda?.latitud ?: planta.latitud,
                longitud = tienda?.longitud ?: planta.longitud,
            )

        private fun esUuid(valor: String): Boolean = runCatching { java.util.UUID.fromString(valor) }.isSuccess

        private fun String?.aEpochSegundos(): Long? = runCatching { Instant.parse(this ?: return null).epochSecond }.getOrNull()

        private fun String?.minutosDesde(epochSegundos: Long): Int =
            runCatching {
                val destino = Instant.parse(this ?: return 0).epochSecond
                ((destino - epochSegundos) / 60).coerceAtLeast(0).toInt()
            }.getOrDefault(0)

        private fun EstadoParada.codigo(): String =
            when (this) {
                EstadoParada.PENDIENTE -> "pending"
                EstadoParada.EN_CURSO -> "arrived"
                EstadoParada.ENTREGADA -> "completed"
            }

        private fun String.aEstadoParada(): EstadoParada =
            when (lowercase()) {
                "completed", "delivered" -> EstadoParada.ENTREGADA
                "arrived", "in_progress" -> EstadoParada.EN_CURSO
                else -> EstadoParada.PENDIENTE
            }

        private fun Ruta.aCache(): RutaCacheDto =
            RutaCacheDto(
                id = id,
                cargaId = cargaId,
                conductorId = conductorId,
                latitudPlanta = planta.latitud,
                longitudPlanta = planta.longitud,
                paradas =
                    paradas.map { parada ->
                        ParadaCacheDto(
                            id = parada.id,
                            establecimientoId = parada.establecimientoId,
                            nombre = parada.nombre,
                            direccion = parada.direccion,
                            latitud = parada.coordenada.latitud,
                            longitud = parada.coordenada.longitud,
                            orden = parada.orden,
                            estado = parada.estado.name,
                            distanciaDesdeAnteriorKm = parada.distanciaDesdeAnteriorKm,
                            distanciaAcumuladaKm = parada.distanciaAcumuladaKm,
                            etaMinutosAcumulado = parada.etaMinutosAcumulado,
                        )
                    },
                trazado =
                    trazado.map { punto ->
                        PuntoCacheDto(latitud = punto.latitud, longitud = punto.longitud)
                    },
                distanciaTotalKm = distanciaTotalKm,
                etaTotalMinutos = etaTotalMinutos,
                actualizadaEnEpochSegundos = actualizadaEnEpochSegundos,
                version = version,
            )

        private fun RutaCacheDto.aDominio(): Ruta {
            val planta = Coordenada(latitudPlanta, longitudPlanta)
            return Ruta(
                id = id,
                cargaId = cargaId,
                conductorId = conductorId,
                planta = planta,
                paradas =
                    paradas.map { parada ->
                        ParadaRuta(
                            id = parada.id,
                            establecimientoId = parada.establecimientoId,
                            nombre = parada.nombre,
                            direccion = parada.direccion,
                            coordenada = Coordenada(parada.latitud, parada.longitud),
                            orden = parada.orden,
                            estado = EstadoParada.valueOf(parada.estado),
                            distanciaDesdeAnteriorKm = parada.distanciaDesdeAnteriorKm,
                            distanciaAcumuladaKm = parada.distanciaAcumuladaKm,
                            etaMinutosAcumulado = parada.etaMinutosAcumulado,
                        )
                    },
                distanciaTotalKm = distanciaTotalKm,
                etaTotalMinutos = etaTotalMinutos,
                trazado =
                    if (trazado.isEmpty()) {
                        listOf(planta) + paradas.map { Coordenada(it.latitud, it.longitud) }
                    } else {
                        trazado.map { Coordenada(it.latitud, it.longitud) }
                    },
                actualizadaEnEpochSegundos = actualizadaEnEpochSegundos,
                version = version,
            )
        }
    }

/** Imagen serializable de una ruta en la cache Room del flavor full. */
@Serializable
private data class RutaCacheDto(
    @SerialName("id") val id: String,
    @SerialName("carga_id") val cargaId: String,
    @SerialName("conductor_id") val conductorId: String,
    @SerialName("latitud_planta") val latitudPlanta: Double,
    @SerialName("longitud_planta") val longitudPlanta: Double,
    @SerialName("paradas") val paradas: List<ParadaCacheDto>,
    @SerialName("trazado") val trazado: List<PuntoCacheDto> = emptyList(),
    @SerialName("distancia_total_km") val distanciaTotalKm: Double,
    @SerialName("eta_total_minutos") val etaTotalMinutos: Int,
    @SerialName("actualizada_en") val actualizadaEnEpochSegundos: Long,
    @SerialName("version") val version: Int,
)

/** Punto del trazado vial guardado en Room para funcionar sin red. */
@Serializable
private data class PuntoCacheDto(
    @SerialName("latitud") val latitud: Double,
    @SerialName("longitud") val longitud: Double,
)

@Serializable
private data class ParadaCacheDto(
    @SerialName("id") val id: String,
    @SerialName("establecimiento_id") val establecimientoId: String,
    @SerialName("nombre") val nombre: String,
    @SerialName("direccion") val direccion: String,
    @SerialName("latitud") val latitud: Double,
    @SerialName("longitud") val longitud: Double,
    @SerialName("orden") val orden: Int,
    @SerialName("estado") val estado: String,
    @SerialName("distancia_anterior_km") val distanciaDesdeAnteriorKm: Double,
    @SerialName("distancia_acumulada_km") val distanciaAcumuladaKm: Double,
    @SerialName("eta_minutos") val etaMinutosAcumulado: Int,
)
