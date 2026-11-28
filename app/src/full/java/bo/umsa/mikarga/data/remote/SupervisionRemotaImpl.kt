package bo.umsa.mikarga.data.remote

import bo.umsa.mikarga.domain.model.ConductorActivo
import bo.umsa.mikarga.domain.service.SupervisionRemota
import javax.inject.Inject
import javax.inject.Singleton

/** Supervision real: el backend filtra los conductores con recorrido activo. */
@Singleton
class SupervisionRemotaImpl
    @Inject
    constructor(
        private val api: MiKargaApi,
    ) : SupervisionRemota {
        override suspend fun conductoresActivos(): List<ConductorActivo> =
            api.supervision().drivers.map { dto ->
                ConductorActivo(
                    conductorId = dto.driverId,
                    nombre = dto.driverName.orEmpty(),
                    cargaId = dto.loadId.orEmpty(),
                    rutaId = dto.routeId.orEmpty(),
                    version = dto.version,
                    siguienteParadaId = dto.nextStopId.orEmpty(),
                    siguienteEstablecimientoId = dto.nextStoreId.orEmpty(),
                    eta = dto.eta,
                )
            }
    }
