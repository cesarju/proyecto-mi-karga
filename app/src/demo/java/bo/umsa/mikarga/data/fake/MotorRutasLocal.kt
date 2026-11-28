package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.EstadoParada
import bo.umsa.mikarga.domain.model.ParadaRuta
import bo.umsa.mikarga.domain.model.PenalizacionTrafico
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SolicitudParada
import bo.umsa.mikarga.domain.reglas.GeometriaRutas
import bo.umsa.mikarga.domain.reglas.MotorVecinoMasCercano
import bo.umsa.mikarga.domain.service.Reloj
import bo.umsa.mikarga.domain.service.RoutingService
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Motor de rutas local del flavor demo: Vecino Mas Cercano sin servicios externos. */
@Singleton
class MotorRutasLocal
    @Inject
    constructor(
        private val reloj: Reloj,
    ) : RoutingService {
        override fun calcular(
            planta: Coordenada,
            paradas: List<SolicitudParada>,
            velocidadKmH: Double,
        ): Ruta {
            val ordenadas = MotorVecinoMasCercano.ordenar(planta, paradas, velocidadKmH)
            return construir(
                id = "rut-${UUID.randomUUID()}",
                cargaId = "",
                conductorId = "",
                planta = planta,
                paradas = ordenadas,
                version = 1,
                penalizacion = null,
            )
        }

        override fun recalcular(
            ruta: Ruta,
            posicion: Coordenada,
            velocidadKmH: Double,
            penalizacion: PenalizacionTrafico?,
            alternativa: Boolean,
        ): Ruta {
            val entregadas = ruta.paradas.filter { it.estado == EstadoParada.ENTREGADA }
            val pendientes =
                ruta.pendientes.map { parada ->
                    SolicitudParada(
                        establecimientoId = parada.establecimientoId,
                        nombre = parada.nombre,
                        direccion = parada.direccion,
                        coordenada = parada.coordenada,
                    )
                }
            val reordenadas =
                MotorVecinoMasCercano.ordenar(
                    inicio = posicion,
                    solicitudes = pendientes,
                    velocidadKmH = velocidadKmH,
                    ordenInicial = entregadas.size + 1,
                    distanciaInicialKm = entregadas.lastOrNull()?.distanciaAcumuladaKm ?: 0.0,
                    alternativa = alternativa,
                    penalizacion = penalizacion,
                )
            return construir(
                id = ruta.id,
                cargaId = ruta.cargaId,
                conductorId = ruta.conductorId,
                planta = ruta.planta,
                paradas = entregadas + reordenadas,
                version = ruta.version + 1,
                penalizacion = penalizacion,
            )
        }

        override fun distanciaMetros(
            origen: Coordenada,
            destino: Coordenada,
        ): Double = GeometriaRutas.distanciaMetros(origen, destino)

        private fun construir(
            id: String,
            cargaId: String,
            conductorId: String,
            planta: Coordenada,
            paradas: List<ParadaRuta>,
            version: Int,
            penalizacion: PenalizacionTrafico?,
        ): Ruta =
            Ruta(
                id = id,
                cargaId = cargaId,
                conductorId = conductorId,
                planta = planta,
                paradas = paradas,
                distanciaTotalKm = paradas.maxOfOrNull { it.distanciaAcumuladaKm } ?: 0.0,
                etaTotalMinutos = paradas.maxOfOrNull { it.etaMinutosAcumulado } ?: 0,
                trazado = listOf(planta) + paradas.map { it.coordenada },
                actualizadaEnEpochSegundos = reloj.ahoraEpochSegundos(),
                version = version,
                penalizacion = penalizacion,
            )
    }
