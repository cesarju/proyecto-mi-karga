package bo.umsa.mikarga.domain.service

import bo.umsa.mikarga.domain.model.Coordenada
import bo.umsa.mikarga.domain.model.ParametrosRuta
import bo.umsa.mikarga.domain.model.PenalizacionTrafico
import bo.umsa.mikarga.domain.model.Ruta
import bo.umsa.mikarga.domain.model.SolicitudParada
import javax.inject.Inject
import javax.inject.Singleton

/** Adapta el motor local al contrato remoto para demo y pruebas. */
@Singleton
class RemoteRoutingServiceLocal
    @Inject
    constructor(
        private val routing: RoutingService,
    ) : RemoteRoutingService {
        override suspend fun optimizar(
            planta: Coordenada,
            paradas: List<SolicitudParada>,
        ): Ruta = routing.calcular(planta, paradas, ParametrosRuta.VELOCIDAD_URBANA_KMH)

        override suspend fun recalcular(
            ruta: Ruta,
            posicion: Coordenada,
            penalizacion: PenalizacionTrafico?,
            alternativa: Boolean,
            historial: List<Coordenada>,
            incidenciaGrave: Boolean,
            cargaModificada: Boolean,
        ): Ruta =
            routing.recalcular(
                ruta = ruta,
                posicion = posicion,
                velocidadKmH = ParametrosRuta.VELOCIDAD_URBANA_KMH,
                penalizacion = penalizacion,
                alternativa = alternativa,
            )
    }
