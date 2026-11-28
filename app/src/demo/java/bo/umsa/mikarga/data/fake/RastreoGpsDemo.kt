package bo.umsa.mikarga.data.fake

import bo.umsa.mikarga.core.AppConstants
import bo.umsa.mikarga.domain.service.EstadoGps
import bo.umsa.mikarga.domain.service.RastreoGps
import javax.inject.Inject
import javax.inject.Singleton

/** Demo: GPS y permisos verificados de forma simulada, sin servicios del sistema. */
@Singleton
class RastreoGpsDemo
    @Inject
    constructor() : RastreoGps {
        override fun estado(): EstadoGps =
            EstadoGps(
                permisosConcedidos = true,
                gpsActivo = true,
                segundoPlanoDisponible = true,
            )

        override fun permisosNecesarios(): List<String> = emptyList()

        override fun onResultadoPermisos(concedidos: Boolean) = Unit

        override fun intervaloMs(): Long = AppConstants.GPS_INTERVAL_SECONDS * 1_000L

        override fun iniciar(cargaId: String) = Unit

        override fun detener() = Unit
    }
