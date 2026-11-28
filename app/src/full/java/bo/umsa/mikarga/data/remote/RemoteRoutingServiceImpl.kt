package bo.umsa.mikarga.data.remote

import bo.umsa.mikarga.data.remote.dto.CoordenadaDto
import bo.umsa.mikarga.data.remote.dto.OptimizarRutaRequestDto
import bo.umsa.mikarga.data.remote.dto.ParadaSolicitudDto
import bo.umsa.mikarga.data.remote.dto.RecalcularRutaRequestDto
import bo.umsa.mikarga.data.remote.dto.RutaRemoteDto
import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.PenalizacionTrafico
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SolicitudParada
import bo.umsa.mikarga.domain.service.RemoteRoutingService
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Consumo real de las Edge Functions de rutas.
 *
 * El identificador enviado al backend es el external_id de la carga, que el
 * servidor resuelve al UUID de ruta. Ante falta de red o cambio no relevante
 * se devuelve `null` y el caso de usa usa el motor local como respaldo.
 */
@Singleton
class RemoteRoutingServiceImpl
    @Inject
    constructor(
        private val api: MiKargaApi,
    ) : RemoteRoutingService {
        override suspend fun optimizar(
            planta: Coordenada,
            paradas: List<SolicitudParada>,
        ): Ruta? =
            ejecutar {
                val respuesta =
                    api.optimizarRuta(
                        OptimizarRutaRequestDto(
                            plant = planta.dto(),
                            stops =
                                paradas.map {
                                    ParadaSolicitudDto(
                                        establishmentId = it.establecimientoId,
                                        lat = it.coordenada.latitud,
                                        lng = it.coordenada.longitud,
                                    )
                                },
                        ),
                    )
                val plantilla =
                    Ruta(
                        id = "remota-${UUID.randomUUID()}",
                        cargaId = "",
                        conductorId = "",
                        planta = planta,
                        paradas = emptyList(),
                        distanciaTotalKm = respuesta.totalKm,
                        etaTotalMinutos = respuesta.etaMinutes,
                        trazado = listOf(planta),
                        actualizadaEnEpochSegundos = Instant.now().epochSecond,
                    )
                respuesta.aDominio(plantilla, paradas, Instant.now().epochSecond)
            }

        override suspend fun recalcular(
            ruta: Ruta,
            posicion: Coordenada,
            penalizacion: PenalizacionTrafico?,
            alternativa: Boolean,
            historial: List<Coordenada>,
            incidenciaGrave: Boolean,
            cargaModificada: Boolean,
        ): Ruta? =
            ejecutar {
                val routeId = ruta.cargaId.ifBlank { ruta.id }
                if (alternativa) {
                    val respuesta = api.alternativasRuta(routeId)
                    val primera =
                        respuesta.alternatives.firstOrNull { it.order.isNotEmpty() }
                            ?: return@ejecutar null
                    return@ejecutar primera.aDominio(ruta, solicitudes(ruta), Instant.now().epochSecond)
                }
                val respuesta =
                    api.recalcularRutaRemota(
                        RecalcularRutaRequestDto(
                            routeId = routeId,
                            position = posicion.dto(),
                            // Dos lecturas consecutivas reales permiten al
                            // backend aplicar la regla de desvio > 300 m.
                            positions = (historial + posicion).takeLast(2).map { it.dto() },
                            highSeverityIncident = penalizacion != null || incidenciaGrave,
                            loadChanged = cargaModificada,
                        ),
                    )
                if (respuesta.recalculated != true || respuesta.order.isEmpty()) {
                    return@ejecutar null
                }
                respuesta.aDominio(ruta, solicitudes(ruta), Instant.now().epochSecond)
            }

        /** Aísla fallos de red sin cancelar la corutina del servicio/worker. */
        private suspend fun <T> ejecutar(accion: suspend () -> T?): T? =
            try {
                accion()
            } catch (cancelada: CancellationException) {
                throw cancelada
            } catch (_: Exception) {
                null
            }

        private fun solicitudes(ruta: Ruta): List<SolicitudParada> =
            ruta.paradas.map {
                SolicitudParada(
                    establecimientoId = it.establecimientoId,
                    nombre = it.nombre,
                    direccion = it.direccion,
                    coordenada = it.coordenada,
                )
            }

        private fun Coordenada.dto(): CoordenadaDto = CoordenadaDto(lat = latitud, lng = longitud)

        private fun RutaRemoteDto.aDominio(
            base: Ruta,
            solicitudes: List<SolicitudParada>,
            ahoraEpochSegundos: Long,
        ): Ruta {
            val porEstablecimiento = solicitudes.associateBy { it.establecimientoId }
            var acumuladoKm = 0.0
            val paradas =
                order.map { remota ->
                    val solicitud = porEstablecimiento[remota.establishmentId]
                    val distanciaKm = remota.distanceMeters / 1_000.0
                    acumuladoKm += distanciaKm
                    ParadaRuta(
                        id = remota.id,
                        establecimientoId = remota.establishmentId,
                        nombre = solicitud?.nombre ?: remota.establishmentId,
                        direccion = solicitud?.direccion.orEmpty(),
                        coordenada = solicitud?.coordenada ?: base.planta,
                        orden = remota.seq,
                        estado = remota.status.estado(),
                        distanciaDesdeAnteriorKm = distanciaKm,
                        distanciaAcumuladaKm = acumuladoKm,
                        etaMinutosAcumulado = remota.eta?.minutesDesde(ahoraEpochSegundos) ?: 0,
                    )
                }
            return base.copy(
                id = base.id,
                cargaId = base.cargaId,
                version = version ?: base.version,
                paradas = paradas,
                distanciaTotalKm = totalKm,
                etaTotalMinutos = etaMinutes,
                trazado = listOf(base.planta) + paradas.map { it.coordenada },
                actualizadaEnEpochSegundos = ahoraEpochSegundos,
            )
        }

        private fun String.estado(): EstadoParada =
            when (lowercase()) {
                "completed", "delivered", "arrived" -> EstadoParada.ENTREGADA
                "in_progress" -> EstadoParada.EN_CURSO
                else -> EstadoParada.PENDIENTE
            }

        private fun String.minutesDesde(epochSegundos: Long): Int =
            runCatching {
                val instant = Instant.parse(this)
                ((instant.epochSecond - epochSegundos) / 60).coerceAtLeast(0).toInt()
            }.getOrDefault(0)
    }
